package com.deaph.flipper.badusb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

enum class DuckyRunPhase {
    IDLE,
    WAITING_HOST,
    RUNNING,
    DELAY,
    PAUSED,
    WAIT_BUTTON,
    DONE,
    ERROR
}

data class DuckyRunStatus(
    val phase: DuckyRunPhase = DuckyRunPhase.IDLE,
    val scriptName: String = "",
    val layoutName: String = "fr-FR",
    val currentLine: Int = 0,
    val totalLines: Int = 0,
    val elapsedMs: Long = 0,
    val delayRemainingMs: Long = 0,
    val errorText: String = ""
) {
    val progressPercent: Int
        get() = when {
            phase == DuckyRunPhase.DONE -> 100
            totalLines <= 0 -> 0
            else -> ((currentLine.coerceIn(0, totalLines)) * 100) / totalLines
        }
}

interface HidSink {
    fun isConnected(): Boolean
    fun pressKey(modifierMask: Int, keycode: Int)
    fun holdKey(modifierMask: Int, keycode: Int)
    fun releaseKey(modifierMask: Int, keycode: Int)
    fun releaseAll()
    fun pressMouse(buttonMask: Int)
    fun releaseMouse(buttonMask: Int)
    fun moveMouse(dx: Int, dy: Int)
    fun scrollMouse(delta: Int)
    fun pressMedia(usage: Int)
}

class KeymapLayout(
    val name: String,
    private val asciiTable: IntArray
) {
    fun lookup(ch: Char): Pair<Int, Int>? {
        val code = ch.code
        if (code !in 0..127) return null
        val packed = asciiTable[code]
        val key = packed and 0xFF
        if (key == 0) return null
        val mod = (packed ushr 8) and 0xFF
        return mod to key
    }

    companion object {
        fun fromKlBytes(name: String, bytes: ByteArray): KeymapLayout {
            val table = IntArray(128)
            val count = minOf(128, bytes.size / 2)
            for (i in 0 until count) {
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt() and 0xFF
                table[i] = (hi shl 8) or lo
            }
            return KeymapLayout(name, table)
        }

        fun defaultUs(): KeymapLayout {
            val table = IntArray(128)
            table[' '.code] = 0x2C
            table['\t'.code] = 0x2B
            table['\n'.code] = 0x28
            for (c in 'a'..'z') {
                table[c.code] = 0x04 + (c - 'a')
                table[c.uppercaseChar().code] = 0x0200 or (0x04 + (c - 'a'))
            }
            for (c in '1'..'9') {
                table[c.code] = 0x1E + (c - '1')
            }
            table['0'.code] = 0x27
            table['!'.code] = 0x021E
            table['@'.code] = 0x021F
            table['#'.code] = 0x0220
            table['$'.code] = 0x0221
            table['%'.code] = 0x0222
            table['^'.code] = 0x0223
            table['&'.code] = 0x0224
            table['*'.code] = 0x0225
            table['('.code] = 0x0226
            table[')'.code] = 0x0227
            table['-'.code] = 0x2D
            table['_'.code] = 0x022D
            table['='.code] = 0x2E
            table['+'.code] = 0x022E
            table['['.code] = 0x2F
            table['{'.code] = 0x022F
            table[']'.code] = 0x30
            table['}'.code] = 0x0230
            table['\\'.code] = 0x31
            table['|'.code] = 0x0231
            table[';'.code] = 0x33
            table[':'.code] = 0x0233
            table['\''.code] = 0x34
            table['"'.code] = 0x0234
            table['`'.code] = 0x35
            table['~'.code] = 0x0235
            table[','.code] = 0x36
            table['<'.code] = 0x0236
            table['.'.code] = 0x37
            table['>'.code] = 0x0237
            table['/'.code] = 0x38
            table['?'.code] = 0x0238
            return KeymapLayout("en-US", table)
        }
    }
}

object DuckyScriptEngine {

    private const val MOD_CTRL = 0x01
    private const val MOD_SHIFT = 0x02
    private const val MOD_ALT = 0x04
    private const val MOD_GUI = 0x08

    private val MODIFIERS = mapOf(
        "CTRL" to MOD_CTRL,
        "CONTROL" to MOD_CTRL,
        "SHIFT" to MOD_SHIFT,
        "ALT" to MOD_ALT,
        "GUI" to MOD_GUI,
        "WINDOWS" to MOD_GUI,
        "COMMAND" to MOD_GUI,
        "CMD" to MOD_GUI
    )

    private val SPECIAL_KEYS = mapOf(
        "DOWNARROW" to 0x51, "DOWN" to 0x51,
        "LEFTARROW" to 0x50, "LEFT" to 0x50,
        "RIGHTARROW" to 0x4F, "RIGHT" to 0x4F,
        "UPARROW" to 0x52, "UP" to 0x52,
        "ENTER" to 0x28, "RETURN" to 0x28,
        "BREAK" to 0x48, "PAUSE" to 0x48,
        "CAPSLOCK" to 0x39,
        "DELETE" to 0x4C, "DEL" to 0x4C,
        "BACKSPACE" to 0x2A,
        "END" to 0x4D,
        "ESC" to 0x29, "ESCAPE" to 0x29,
        "HOME" to 0x4A,
        "INSERT" to 0x49,
        "NUMLOCK" to 0x53,
        "PAGEUP" to 0x4B,
        "PAGEDOWN" to 0x4E,
        "PRINTSCREEN" to 0x46,
        "SCROLLLOCK" to 0x47,
        "SPACE" to 0x2C,
        "TAB" to 0x2B,
        "MENU" to 0x65, "APP" to 0x65,
        "F1" to 0x3A, "F2" to 0x3B, "F3" to 0x3C, "F4" to 0x3D,
        "F5" to 0x3E, "F6" to 0x3F, "F7" to 0x40, "F8" to 0x41,
        "F9" to 0x42, "F10" to 0x43, "F11" to 0x44, "F12" to 0x45,
        "F13" to 0x68, "F14" to 0x69, "F15" to 0x6A, "F16" to 0x6B,
        "F17" to 0x6C, "F18" to 0x6D, "F19" to 0x6E, "F20" to 0x6F,
        "F21" to 0x70, "F22" to 0x71, "F23" to 0x72, "F24" to 0x73
    )

    private val MOUSE_BUTTONS = mapOf(
        "LEFTCLICK" to 0x01, "LEFT_CLICK" to 0x01,
        "RIGHTCLICK" to 0x02, "RIGHT_CLICK" to 0x02,
        "MIDDLECLICK" to 0x04, "MIDDLE_CLICK" to 0x04,
        "WHEELCLICK" to 0x04, "WHEEL_CLICK" to 0x04
    )

    private val MEDIA_KEYS = mapOf(
        "POWER" to 0x0030,
        "SLEEP" to 0x0034,
        "PLAY" to 0x00B0,
        "PAUSE" to 0x00B1,
        "PLAY_PAUSE" to 0x00CD,
        "NEXT_TRACK" to 0x00B5,
        "PREV_TRACK" to 0x00B6,
        "STOP" to 0x00B7,
        "MUTE" to 0x00E2,
        "VOLUME_UP" to 0x00E9,
        "VOLUME_DOWN" to 0x00EA,
        "BRIGHT_UP" to 0x006F,
        "BRIGHT_DOWN" to 0x0070,
        "HOME" to 0x0223,
        "BACK" to 0x0224,
        "FORWARD" to 0x0225,
        "REFRESH" to 0x0227
    )

    sealed class Action {
        data object NoOp : Action()
        data class Delay(val ms: Long) : Action()
        data class SetDefaultDelay(val ms: Long) : Action()
        data class SetStringDelay(val ms: Long, val defaultScope: Boolean) : Action()
        data class TypeString(val text: String, val pressEnter: Boolean) : Action()
        data class AltString(val text: String) : Action()
        data class RepeatLast(val count: Int) : Action()
        data class KeyCombo(val modifiers: Int, val keycode: Int, val charLookup: Char?) : Action()
        data class HoldKey(val keyOrMouse: String) : Action()
        data class ReleaseKey(val keyOrMouse: String) : Action()
        data class MouseClick(val buttonMask: Int) : Action()
        data class MouseMove(val dx: Int, val dy: Int) : Action()
        data class MouseScroll(val delta: Int) : Action()
        data class MediaKey(val usage: Int) : Action()
        data object WaitForButton : Action()
        data class Error(val message: String) : Action()
    }

    fun extractBleIdName(script: String): String? {
        val first = script.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: return null
        if (!first.startsWith("BLE_ID", true) && !first.startsWith("BT_ID", true)) return null
        val parts = first.split(Regex("\\s+"), limit = 3)
        return parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.take(24)
    }

    fun parseLine(rawLine: String, layout: KeymapLayout): Action {
        val line = rawLine.trimEnd('\r')
        val trimmed = line.trimStart()
        if (trimmed.isEmpty()) return Action.NoOp

        val spaceIdx = trimmed.indexOf(' ')
        val cmd = (if (spaceIdx >= 0) trimmed.substring(0, spaceIdx) else trimmed).uppercase()
        val arg = if (spaceIdx >= 0) trimmed.substring(spaceIdx + 1) else ""

        return when (cmd) {
            "REM", "ID", "BT_ID", "BLE_ID" -> Action.NoOp
            "DELAY" -> {
                val ms = arg.trim().toLongOrNull()
                if (ms != null && ms > 0) Action.Delay(ms) else Action.Error("DELAY invalide: $arg")
            }
            "DEFAULT_DELAY", "DEFAULTDELAY" -> {
                val ms = arg.trim().toLongOrNull()
                if (ms != null && ms >= 0) Action.SetDefaultDelay(ms) else Action.Error("DEFAULT_DELAY invalide")
            }
            "STRINGDELAY", "STRING_DELAY" -> {
                val ms = arg.trim().toLongOrNull()
                if (ms != null && ms >= 0) Action.SetStringDelay(ms, defaultScope = false) else Action.Error("STRINGDELAY invalide")
            }
            "DEFAULT_STRING_DELAY", "DEFAULTSTRINGDELAY" -> {
                val ms = arg.trim().toLongOrNull()
                if (ms != null && ms >= 0) Action.SetStringDelay(ms, defaultScope = true) else Action.Error("DEFAULT_STRING_DELAY invalide")
            }
            "STRING" -> Action.TypeString(arg, pressEnter = false)
            "STRINGLN" -> Action.TypeString(arg, pressEnter = true)
            "ALTSTRING", "ALTCODE" -> Action.AltString(arg)
            "ALTCHAR" -> Action.AltString(arg.trim().toIntOrNull()?.toChar()?.toString().orEmpty())
            "SYSRQ" -> {
                val key = arg.trim().firstOrNull()?.let { layout.lookup(it)?.second } ?: 0
                Action.KeyCombo(MOD_ALT, 0x46, null).let { if (key == 0) it else Action.KeyCombo(MOD_ALT, key, null) }
            }
            "REPEAT" -> {
                val count = arg.trim().toIntOrNull()
                if (count != null && count > 0) Action.RepeatLast(count) else Action.Error("REPEAT invalide")
            }
            "HOLD" -> Action.HoldKey(arg.trim())
            "RELEASE" -> Action.ReleaseKey(arg.trim())
            "WAIT_FOR_BUTTON_PRESS" -> Action.WaitForButton
            "MOUSEMOVE", "MOUSE_MOVE" -> {
                val parts = arg.trim().split(Regex("\\s+"))
                val dx = parts.getOrNull(0)?.toIntOrNull()
                val dy = parts.getOrNull(1)?.toIntOrNull()
                if (dx != null && dy != null) Action.MouseMove(dx, dy) else Action.Error("MOUSEMOVE invalide")
            }
            "MOUSESCROLL", "MOUSE_SCROLL" -> {
                val delta = arg.trim().toIntOrNull()
                if (delta != null) Action.MouseScroll(delta) else Action.Error("MOUSESCROLL invalide")
            }
            "MEDIA" -> {
                val usage = MEDIA_KEYS[arg.trim().uppercase()]
                if (usage != null) Action.MediaKey(usage) else Action.Error("MEDIA inconnu: $arg")
            }
            else -> {
                val mouseBtn = MOUSE_BUTTONS[trimmed.uppercase()]
                if (mouseBtn != null) return Action.MouseClick(mouseBtn)
                parseKeyCombo(trimmed, layout)
            }
        }
    }

    private fun parseKeyCombo(expr: String, layout: KeymapLayout): Action {
        var remaining = expr.trim()
        if (remaining.isEmpty()) return Action.NoOp
        var mods = 0
        while (remaining.isNotEmpty()) {
            var matchedMod: Pair<String, Int>? = null
            for ((modName, modMask) in MODIFIERS) {
                if (remaining.startsWith(modName, ignoreCase = true)) {
                    val after = remaining.getOrNull(modName.length)
                    if (after == null || after == ' ' || after == '-' || after == '\t') {
                        if (matchedMod == null || modName.length > matchedMod.first.length) {
                            matchedMod = modName to modMask
                        }
                    }
                }
            }
            if (matchedMod == null) break
            mods = mods or matchedMod.second
            val nextIdx = matchedMod.first.length
            remaining = if (nextIdx < remaining.length && (remaining[nextIdx] == ' ' || remaining[nextIdx] == '-')) {
                remaining.substring(nextIdx + 1).trimStart()
            } else {
                remaining.substring(nextIdx).trimStart()
            }
        }
        if (remaining.isEmpty()) return Action.KeyCombo(mods, 0, null)
        val keyToken = remaining.trim()
        val special = SPECIAL_KEYS[keyToken.uppercase()]
        if (special != null) return Action.KeyCombo(mods, special, null)
        if (keyToken.length == 1) {
            val ch = keyToken[0]
            val mapped = layout.lookup(ch)
            if (mapped != null) return Action.KeyCombo(mods or mapped.first, mapped.second, ch)
        }
        return Action.Error("Touche inconnue: $keyToken")
    }

    suspend fun runScript(
        scriptName: String,
        scriptContent: String,
        layout: KeymapLayout,
        sink: HidSink,
        isPaused: () -> Boolean,
        isStopRequested: () -> Boolean,
        waitForButtonResume: suspend () -> Unit,
        onStatus: (DuckyRunStatus) -> Unit
    ) {
        val lines = scriptContent.split('\n').dropLastWhile { it.isBlank() }
        val total = lines.size
        val startMs = System.currentTimeMillis()
        var defaultDelay = 0L
        var defaultStringDelay = 0L
        var nextStringDelay: Long? = null
        var previousAction: Action? = null

        fun emit(phase: DuckyRunPhase, lineIdx: Int, delayRem: Long = 0, err: String = "") {
            onStatus(
                DuckyRunStatus(
                    phase = phase,
                    scriptName = scriptName,
                    layoutName = layout.name,
                    currentLine = lineIdx,
                    totalLines = total,
                    elapsedMs = System.currentTimeMillis() - startMs,
                    delayRemainingMs = delayRem,
                    errorText = err
                )
            )
        }

        suspend fun executeAction(action: Action, lineNum: Int): Boolean {
            when (action) {
                Action.NoOp -> return true
                is Action.Delay -> {
                    var rem = action.ms
                    while (rem > 0) {
                        if (isStopRequested()) return false
                        while (isPaused()) {
                            emit(DuckyRunPhase.PAUSED, lineNum)
                            delay(80)
                            if (isStopRequested()) return false
                        }
                        emit(DuckyRunPhase.DELAY, lineNum, delayRem = rem)
                        val step = minOf(100L, rem)
                        delay(step)
                        rem -= step
                    }
                    return true
                }
                is Action.SetDefaultDelay -> { defaultDelay = action.ms; return true }
                is Action.SetStringDelay -> {
                    if (action.defaultScope) defaultStringDelay = action.ms else nextStringDelay = action.ms
                    return true
                }
                is Action.TypeString -> {
                    val charDelay = nextStringDelay ?: defaultStringDelay
                    nextStringDelay = null
                    for (ch in action.text) {
                        if (isStopRequested()) return false
                        while (isPaused()) {
                            emit(DuckyRunPhase.PAUSED, lineNum)
                            delay(80)
                            if (isStopRequested()) return false
                        }
                        if (ch == '\n') sink.pressKey(0, 0x28)
                        else layout.lookup(ch)?.let { sink.pressKey(it.first, it.second) }
                        delay(maxOf(8L, charDelay))
                    }
                    if (action.pressEnter) {
                        sink.pressKey(0, 0x28)
                        delay(12)
                    }
                    return true
                }
                is Action.AltString -> {
                    for (ch in action.text) {
                        if (isStopRequested()) return false
                        layout.lookup(ch)?.let { sink.pressKey(it.first, it.second) }
                        delay(12)
                    }
                    return true
                }
                is Action.KeyCombo -> { sink.pressKey(action.modifiers, action.keycode); delay(15); return true }
                is Action.HoldKey -> {
                    val mouseBtn = MOUSE_BUTTONS[action.keyOrMouse.uppercase()]
                    if (mouseBtn != null) sink.pressMouse(mouseBtn)
                    else (parseKeyCombo(action.keyOrMouse, layout) as? Action.KeyCombo)?.let { sink.holdKey(it.modifiers, it.keycode) }
                    return true
                }
                is Action.ReleaseKey -> {
                    val mouseBtn = MOUSE_BUTTONS[action.keyOrMouse.uppercase()]
                    if (mouseBtn != null) sink.releaseMouse(mouseBtn)
                    else (parseKeyCombo(action.keyOrMouse, layout) as? Action.KeyCombo)?.let { sink.releaseKey(it.modifiers, it.keycode) }
                    return true
                }
                is Action.MouseClick -> {
                    sink.pressMouse(action.buttonMask)
                    delay(35)
                    sink.releaseMouse(action.buttonMask)
                    return true
                }
                is Action.MouseMove -> { sink.moveMouse(action.dx, action.dy); delay(12); return true }
                is Action.MouseScroll -> { sink.scrollMouse(action.delta); delay(15); return true }
                is Action.MediaKey -> { sink.pressMedia(action.usage); delay(20); return true }
                Action.WaitForButton -> {
                    emit(DuckyRunPhase.WAIT_BUTTON, lineNum)
                    waitForButtonResume()
                    return !isStopRequested()
                }
                is Action.RepeatLast -> return true
                is Action.Error -> { emit(DuckyRunPhase.ERROR, lineNum, err = action.message); return false }
            }
        }

        try {
            if (!sink.isConnected()) {
                emit(DuckyRunPhase.ERROR, 0, err = "PC Bluetooth non connecté")
                return
            }

            for (idx in lines.indices) {
                val lineNum = idx + 1
                if (isStopRequested()) { sink.releaseAll(); emit(DuckyRunPhase.IDLE, lineNum); return }
                while (isPaused()) {
                    emit(DuckyRunPhase.PAUSED, lineNum)
                    delay(80)
                    if (isStopRequested()) { sink.releaseAll(); emit(DuckyRunPhase.IDLE, lineNum); return }
                }
                if (!sink.isConnected()) {
                    sink.releaseAll()
                    emit(DuckyRunPhase.ERROR, lineNum, err = "Connexion perdue")
                    return
                }

                emit(DuckyRunPhase.RUNNING, lineNum)
                val action = parseLine(lines[idx], layout)
                if (action is Action.RepeatLast) {
                    val prev = previousAction
                    if (prev != null) {
                        repeat(action.count) {
                            if (!executeAction(prev, lineNum)) { sink.releaseAll(); return }
                            if (defaultDelay > 0) delay(defaultDelay)
                        }
                    }
                } else {
                    if (!executeAction(action, lineNum)) { sink.releaseAll(); return }
                    if (action !is Action.NoOp && action !is Action.SetDefaultDelay && action !is Action.SetStringDelay) {
                        previousAction = action
                        if (defaultDelay > 0 && action !is Action.Delay) delay(defaultDelay)
                    }
                }
            }
            sink.releaseAll()
            emit(DuckyRunPhase.DONE, total)
        } catch (ce: CancellationException) {
            sink.releaseAll()
            throw ce
        } catch (e: Exception) {
            sink.releaseAll()
            emit(DuckyRunPhase.ERROR, 0, err = e.message ?: "Erreur d'exécution")
        }
    }
}
