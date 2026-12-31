package com.deaph.flipper.viewmodel

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.nfc.Tag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deaph.flipper.badusb.DuckyRunPhase
import com.deaph.flipper.badusb.DuckyRunStatus
import com.deaph.flipper.badusb.DuckyScriptEngine
import com.deaph.flipper.firmware.FirmwareInstallProgress
import com.deaph.flipper.firmware.FirmwareMenuStyle
import com.deaph.flipper.firmware.FirmwarePackageManager
import com.deaph.flipper.firmware.InstalledFirmware
import com.deaph.flipper.game.SnakeDir
import com.deaph.flipper.game.SnakeGameEngine
import com.deaph.flipper.game.SnakeGameState
import com.deaph.flipper.hal.BadKbConnectionState
import com.deaph.flipper.hal.BleBadKbManager
import com.deaph.flipper.hal.BleDeviceEntry
import com.deaph.flipper.hal.BleHalManager
import com.deaph.flipper.hal.DeviceHardwareReport
import com.deaph.flipper.hal.DolphinStats
import com.deaph.flipper.hal.DolphinXpStore
import com.deaph.flipper.hal.FlipperFeedback
import com.deaph.flipper.hal.HardwareProfile
import com.deaph.flipper.hal.IrTransmitter
import com.deaph.flipper.hal.NdefWriteRequest
import com.deaph.flipper.hal.NdefWriteType
import com.deaph.flipper.hal.NfcHalManager
import com.deaph.flipper.hal.NfcScanResult
import com.deaph.flipper.hal.UsbOtgBridge
import com.deaph.flipper.hal.UsbSerialDeviceInfo
import com.deaph.flipper.kali.KaliEngine
import com.deaph.flipper.nativecore.FlipperNativeBridge
import com.deaph.flipper.storage.BadUsbPayload
import com.deaph.flipper.storage.FlipperArchiveStore
import com.deaph.flipper.storage.FlipperAssetsRepo
import com.deaph.flipper.storage.FlipperStoredFile
import com.deaph.flipper.storage.IrButtonPreset
import com.deaph.flipper.storage.IrCategoryBundle
import com.deaph.flipper.storage.IrFileBuilder
import com.deaph.flipper.storage.JsFlipperScript
import com.deaph.flipper.storage.RfidFileAnalyzer
import com.deaph.flipper.storage.SubGhzAnalyzer
import com.deaph.flipper.storage.SubGhzInfo
import com.deaph.flipper.ui.flipper.FlipperSpriteLoader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDisplayMode(val label: String) {
    FLIPPER("Flipper"),
    SIMPLE("Simple")
}

enum class SimpleTab(val label: String) {
    HOME("Accueil"),
    PAYLOADS("Payloads"),
    KALI("Outils"),
    ARCHIVE("SD /ext")
}

enum class PayloadSection(val label: String) {
    BADKB("BadKB"),
    REMOTE("HID Remote"),
    IR("Infrared"),
    NFC("NFC"),
    JS("Scripts JS"),
    RF("Sub-GHz / RFID")
}

enum class FlipperLcdTheme(val label: String) {
    ORANGE("Orange"),
    MATRIX_GREEN("Vert"),
    CYBER_CYAN("Cyan")
}

enum class FlipperShellStyle(val label: String) {
    WHITE("Blanche"),
    BLACK("Noire"),
    TRANSPARENT("Translucide"),
    AMBER("Ambre"),
    SLATE("Titane")
}

enum class FlipperRoute {
    DESKTOP,
    PASSPORT,
    MAIN_MENU,
    BADUSB_LIST,
    BADUSB_RUN,
    BADUSB_BT_HOSTS,
    HID_REMOTE,
    NFC_MENU,
    NFC_READING,
    NFC_RESULT,
    NFC_HCE,
    NFC_SAVED,
    IR_MENU,
    IR_REMOTE,
    IR_SWEEP,
    IR_SAVED,
    SUBGHZ_MENU,
    RFID_MENU,
    RFID_PROTOCOLS,
    JS_LIST,
    JS_RUN,
    BLE_RADAR,
    KALI_MENU,
    KALI_RESULT,
    GPIO_UART,
    ARCHIVE_LIST,
    FILE_PREVIEW,
    FIRMWARES,
    UPDATING,
    SNAKE,
    SETTINGS,
    ABOUT
}

data class FlipperMenuItem(
    val id: String,
    val title: String,
    val iconFolder: String,
    val route: FlipperRoute
)

data class FlipperOsState(
    val route: FlipperRoute = FlipperRoute.DESKTOP,
    val mainMenuIndex: Int = 0,
    val listIndex: Int = 0,
    val dolphinIndex: Int = 0,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lcdTheme: FlipperLcdTheme = FlipperLcdTheme.ORANGE,
    val shellStyle: FlipperShellStyle = FlipperShellStyle.WHITE,
    val menuStyle: FirmwareMenuStyle = FirmwareMenuStyle.LIST,
    val statusBanner: String = "",
    val kaliScreenTitle: String = "",
    val kaliScreenLines: List<String> = emptyList(),
    val previewTitle: String = "",
    val previewLines: List<String> = emptyList(),
    val selectedIrCategoryIndex: Int = 0,
    val lastIrActionLabel: String = "",
    val hidSubMode: Int = 0, // 0=Media, 1=Keynote, 2=TikTok, 3=Jiggler
    val jigglerActive: Boolean = false
)

data class DeaphUiState(
    val displayMode: AppDisplayMode = AppDisplayMode.FLIPPER,
    val simpleTab: SimpleTab = SimpleTab.HOME,
    val payloadSection: PayloadSection = PayloadSection.BADKB,
    val flipperOs: FlipperOsState = FlipperOsState(),
    val dolphin: DolphinStats = DolphinStats(),
    val deviceReport: DeviceHardwareReport? = null,
    val installedFirmwares: List<InstalledFirmware> = emptyList(),
    val activeFirmware: InstalledFirmware = FirmwarePackageManager.builtInFirmware(),
    val installProgress: FirmwareInstallProgress = FirmwareInstallProgress(),
    val badUsbPayloads: List<BadUsbPayload> = emptyList(),
    val selectedPayload: BadUsbPayload? = null,
    val selectedLayout: String = "fr-FR",
    val badKbConn: BadKbConnectionState = BadKbConnectionState(),
    val badKbRun: DuckyRunStatus = DuckyRunStatus(),
    val jsScripts: List<JsFlipperScript> = emptyList(),
    val selectedJsScript: JsFlipperScript? = null,
    val jsOutput: String = "",
    val rfidProtocols: List<Triple<String, String, Int>> = emptyList(),
    val rfidBuildResult: String = "",
    val rfidDecodeResult: String = "",
    val subGhzPreview: SubGhzInfo? = null,
    val subGhzFeedback: String = "",
    val irBuilderResult: String = "",
    val irCategories: List<IrCategoryBundle> = emptyList(),
    val selectedIrCategoryId: String = "tv",
    val irSweepActive: Boolean = false,
    val irSweepIndex: Int = 0,
    val irSweepTotal: Int = 0,
    val lastIrFeedback: String = "",
    val nfcReaderActive: Boolean = false,
    val nfcWriteArmed: Boolean = false,
    val nfcWriteStatus: String = "",
    val lastNfcScan: NfcScanResult? = null,
    val bleScanning: Boolean = false,
    val bleStatus: String = "Appuie sur Scanner pour détecter les appareils.",
    val bleDevices: List<BleDeviceEntry> = emptyList(),
    val gattDetails: List<String> = emptyList(),
    val usbDevices: List<UsbSerialDeviceInfo> = emptyList(),
    val selectedBaudRate: Int = 115200,
    val uartLog: String = "",
    val kaliQuickResult: String = "",
    val terminalOutput: List<String> = listOf(
        "Console DEAPH-Flipper prête. Tape 'help' pour la liste des commandes."
    ),
    val terminalBusy: Boolean = false,
    val archiveFiles: List<FlipperStoredFile> = emptyList(),
    val openedFileName: String = "",
    val openedFilePath: String = "",
    val openedFileContent: String = "",
    val snakeState: SnakeGameState = SnakeGameState()
)

class FlipperViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        val FLIPPER_MENU_ITEMS = listOf(
            FlipperMenuItem("subghz", "Sub-GHz", "Sub1ghz_14", FlipperRoute.SUBGHZ_MENU),
            FlipperMenuItem("rfid", "125 kHz RFID", "125khz_14", FlipperRoute.RFID_MENU),
            FlipperMenuItem("nfc", "NFC", "NFC_14", FlipperRoute.NFC_MENU),
            FlipperMenuItem("ir", "Infrared", "Infrared_14", FlipperRoute.IR_MENU),
            FlipperMenuItem("gpio", "GPIO / UART", "GPIO_14", FlipperRoute.GPIO_UART),
            FlipperMenuItem("badusb", "BadUSB / BadKB", "BadUsb_14", FlipperRoute.BADUSB_LIST),
            FlipperMenuItem("hid", "HID Remote", "U2F_14", FlipperRoute.HID_REMOTE),
            FlipperMenuItem("js", "Scripts JS", "Plugins_14", FlipperRoute.JS_LIST),
            FlipperMenuItem("ble", "Bluetooth", "Debug_14", FlipperRoute.BLE_RADAR),
            FlipperMenuItem("kali", "Réseau / Kali", "Plugins_14", FlipperRoute.KALI_MENU),
            FlipperMenuItem("snake", "Snake", "Debug_14", FlipperRoute.SNAKE),
            FlipperMenuItem("fw", "Firmwares", "Settings_14", FlipperRoute.FIRMWARES),
            FlipperMenuItem("archive", "Archive /ext", "FileManager_14", FlipperRoute.ARCHIVE_LIST),
            FlipperMenuItem("settings", "Settings", "Settings_14", FlipperRoute.SETTINGS)
        )

        val DOLPHIN_FOLDERS = listOf(
            "L1_Laptop_128x51",
            "L2_Coding_in_the_shell_128x64",
            "L3_Hijack_radio_128x64",
            "L2_Hacking_pc_128x64",
            "L1_Waves_128x50"
        )
    }

    private val ctx = application.applicationContext
    private val archiveStore = FlipperArchiveStore(ctx)
    private val xpStore = DolphinXpStore(ctx)
    private val emvAids = FlipperAssetsRepo.loadEmvAidDictionary(ctx)
    private val nfcHal = NfcHalManager(emvAids)
    private val irTx = IrTransmitter(ctx)
    private val bleHal = BleHalManager(ctx)
    private val badKb = BleBadKbManager(ctx)
    private val usbOtg = UsbOtgBridge(ctx)
    private val feedback = FlipperFeedback(ctx)

    private val _uiState = MutableStateFlow(DeaphUiState())
    val uiState: StateFlow<DeaphUiState> = _uiState.asStateFlow()

    private var badKbJob: Job? = null
    private var jigglerJob: Job? = null
    private var irSweepJob: Job? = null
    private var snakeJob: Job? = null
    @Volatile private var badKbStopFlag = false
    @Volatile private var badKbPausedFlag = false
    private var waitForBtnDeferred: CompletableDeferred<Unit>? = null

    init {
        FlipperNativeBridge.initStorage(archiveStore.extRoot)
        viewModelScope.launch {
            badKb.state.collect { conn -> _uiState.update { it.copy(badKbConn = conn) } }
        }
        val irCats = FlipperAssetsRepo.loadIrCategories(ctx)
        val payloads = FlipperAssetsRepo.loadBadUsbPayloads(ctx, archiveStore.badUsbDir)
        val jsScripts = FlipperAssetsRepo.loadJsScripts(ctx, archiveStore.scriptsDir)
        val rfidProtos = FlipperNativeBridge.safeRfidProtocols()
        val fws = FirmwarePackageManager.loadInstalledFirmwares(ctx, archiveStore.updateDir)
        val activeFwId = FirmwarePackageManager.getActiveFirmwareId(ctx)
        val activeFw = fws.firstOrNull { it.id == activeFwId } ?: fws.first()
        val prefStyle = FirmwarePackageManager.getPreferredMenuStyle(ctx)
        val dolphin = xpStore.load()

        _uiState.update {
            it.copy(
                dolphin = dolphin,
                irCategories = irCats,
                badUsbPayloads = payloads,
                selectedPayload = payloads.firstOrNull(),
                jsScripts = jsScripts,
                selectedJsScript = jsScripts.firstOrNull(),
                rfidProtocols = rfidProtos,
                installedFirmwares = fws,
                activeFirmware = activeFw,
                flipperOs = it.flipperOs.copy(menuStyle = prefStyle),
                snakeState = SnakeGameEngine.reset(dolphin.snakeHighScore)
            )
        }
        refreshHardwareAndFiles()
    }

    fun setDisplayMode(mode: AppDisplayMode) {
        feedback.clickNav()
        _uiState.update { it.copy(displayMode = mode) }
    }

    fun selectSimpleTab(tab: SimpleTab) { _uiState.update { it.copy(simpleTab = tab) } }
    fun selectPayloadSection(section: PayloadSection) { _uiState.update { it.copy(payloadSection = section) } }
    fun selectIrCategory(id: String) { _uiState.update { it.copy(selectedIrCategoryId = id) } }
    fun selectPayload(payload: BadUsbPayload) { _uiState.update { it.copy(selectedPayload = payload) } }
    fun selectKeyboardLayout(layout: String) { _uiState.update { it.copy(selectedLayout = layout) } }
    fun selectBaudRate(baud: Int) { _uiState.update { it.copy(selectedBaudRate = baud) } }
    fun setShellStyle(style: FlipperShellStyle) { _uiState.update { it.copy(flipperOs = it.flipperOs.copy(shellStyle = style)) } }
    fun setMenuStyle(style: FirmwareMenuStyle) {
        FirmwarePackageManager.setPreferredMenuStyle(ctx, style)
        _uiState.update { it.copy(flipperOs = it.flipperOs.copy(menuStyle = style)) }
    }

    fun refreshHardwareAndFiles() {
        val report = HardwareProfile.inspect(ctx)
        val usb = usbOtg.listAttachedDevices()
        val files = archiveStore.listFiles()
        val payloads = FlipperAssetsRepo.loadBadUsbPayloads(ctx, archiveStore.badUsbDir)
        val jsScripts = FlipperAssetsRepo.loadJsScripts(ctx, archiveStore.scriptsDir)
        val fws = FirmwarePackageManager.loadInstalledFirmwares(ctx, archiveStore.updateDir)
        val activeFwId = FirmwarePackageManager.getActiveFirmwareId(ctx)
        val activeFw = fws.firstOrNull { it.id == activeFwId } ?: fws.first()
        badKb.refreshStatus()

        _uiState.update { cur ->
            val updatedSel = cur.selectedPayload?.let { s -> payloads.firstOrNull { it.id == s.id } } ?: payloads.firstOrNull()
            val updatedJs = cur.selectedJsScript?.let { s -> jsScripts.firstOrNull { it.id == s.id } } ?: jsScripts.firstOrNull()
            cur.copy(
                deviceReport = report,
                usbDevices = usb,
                archiveFiles = files,
                badUsbPayloads = payloads,
                selectedPayload = updatedSel,
                jsScripts = jsScripts,
                selectedJsScript = updatedJs,
                installedFirmwares = fws,
                activeFirmware = activeFw
            )
        }
    }

    // --- Firmware Installer (.tgz / .tar.gz / .zip) ---

    fun installFirmwarePackage(uri: Uri, displayName: String) {
        _uiState.update {
            it.copy(
                installProgress = FirmwareInstallProgress(true, "Préparation...", 5),
                flipperOs = it.flipperOs.copy(route = FlipperRoute.UPDATING)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val res = FirmwarePackageManager.installFromUri(
                context = ctx,
                uri = uri,
                displayName = displayName,
                extRoot = archiveStore.extRoot
            ) { stage, pct ->
                _uiState.update { it.copy(installProgress = FirmwareInstallProgress(true, stage, pct)) }
            }
            FlipperSpriteLoader.clearCustomCache()
            res.fold(
                onSuccess = { fw ->
                    xpStore.addXp(40)
                    feedback.success()
                    refreshHardwareAndFiles()
                    _uiState.update {
                        it.copy(
                            dolphin = xpStore.load(),
                            activeFirmware = fw,
                            installProgress = FirmwareInstallProgress(false, "Installé : ${fw.name}", 100),
                            flipperOs = it.flipperOs.copy(
                                route = FlipperRoute.DESKTOP,
                                menuStyle = fw.menuStyle,
                                statusBanner = "${fw.name} actif !"
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            installProgress = FirmwareInstallProgress(false, "", 0, err.message ?: "Échec installation")
                        )
                    }
                }
            )
        }
    }

    fun activateFirmware(fw: InstalledFirmware) {
        FirmwarePackageManager.setActiveFirmwareId(ctx, fw.id)
        FirmwarePackageManager.setPreferredMenuStyle(ctx, fw.menuStyle)
        FlipperSpriteLoader.clearCustomCache()
        feedback.success()
        _uiState.update {
            it.copy(
                activeFirmware = fw,
                flipperOs = it.flipperOs.copy(menuStyle = fw.menuStyle, statusBanner = "${fw.name} actif")
            )
        }
    }

    // --- BadKB & HID Remote ---

    fun connectBadKbHost(address: String) { badKb.connectHost(address) }
    fun disconnectBadKbHost() { stopJiggler(); badKb.disconnectHost() }

    fun sendHidKey(modifier: Int, keycode: Int) {
        viewModelScope.launch(Dispatchers.IO) { badKb.tapKey(modifier, keycode) }
    }

    fun sendHidConsumer(usage: Int) {
        viewModelScope.launch(Dispatchers.IO) { badKb.tapConsumer(usage) }
    }

    fun sendHidMouseMove(dx: Int, dy: Int) {
        viewModelScope.launch(Dispatchers.IO) { badKb.sendMouseReport(0, dx, dy, 0) }
    }

    fun sendHidMouseClick(btn: Int) {
        viewModelScope.launch(Dispatchers.IO) { badKb.clickMouse(btn) }
    }

    fun sendHidMouseScroll(delta: Int) {
        viewModelScope.launch(Dispatchers.IO) { badKb.sendMouseReport(0, 0, 0, delta) }
    }

    fun toggleMouseJiggler() {
        if (_uiState.value.flipperOs.jigglerActive) {
            stopJiggler()
            return
        }
        if (!_uiState.value.badKbConn.isConnected) return
        _uiState.update { it.copy(flipperOs = it.flipperOs.copy(jigglerActive = true)) }
        jigglerJob = viewModelScope.launch(Dispatchers.IO) {
            var dir = 1
            while (_uiState.value.flipperOs.jigglerActive && _uiState.value.badKbConn.isConnected) {
                badKb.sendMouseReport(0, dir * 4, 0, 0)
                dir = -dir
                delay(1500)
            }
            _uiState.update { it.copy(flipperOs = it.flipperOs.copy(jigglerActive = false)) }
        }
    }

    private fun stopJiggler() {
        jigglerJob?.cancel()
        jigglerJob = null
        _uiState.update { it.copy(flipperOs = it.flipperOs.copy(jigglerActive = false)) }
    }

    fun startOrStopBadKb(payload: BadUsbPayload? = _uiState.value.selectedPayload) {
        val target = payload ?: return
        val phase = _uiState.value.badKbRun.phase
        if (phase == DuckyRunPhase.RUNNING || phase == DuckyRunPhase.DELAY || phase == DuckyRunPhase.PAUSED) {
            stopBadKb()
            return
        }
        if (phase == DuckyRunPhase.WAIT_BUTTON) {
            waitForBtnDeferred?.complete(Unit)
            return
        }
        _uiState.update { it.copy(selectedPayload = target) }
        if (!_uiState.value.badKbConn.isConnected) {
            _uiState.update {
                it.copy(
                    badKbRun = DuckyRunStatus(
                        phase = DuckyRunPhase.ERROR,
                        scriptName = target.title,
                        layoutName = it.selectedLayout,
                        errorText = "Associe d'abord un PC en Bluetooth"
                    )
                )
            }
            return
        }
        badKbStopFlag = false
        badKbPausedFlag = false
        val layout = FlipperAssetsRepo.loadKeymap(ctx, _uiState.value.selectedLayout)
        val sink = badKb.createHidSink()
        badKbJob?.cancel()
        badKbJob = viewModelScope.launch(Dispatchers.IO) {
            DuckyScriptEngine.runScript(
                scriptName = target.title,
                scriptContent = target.script,
                layout = layout,
                sink = sink,
                isPaused = { badKbPausedFlag },
                isStopRequested = { badKbStopFlag },
                waitForButtonResume = {
                    val def = CompletableDeferred<Unit>()
                    waitForBtnDeferred = def
                    def.await()
                    waitForBtnDeferred = null
                },
                onStatus = { status ->
                    _uiState.update { it.copy(badKbRun = status) }
                    if (status.phase == DuckyRunPhase.DONE) {
                        val updated = xpStore.addXp(25)
                        _uiState.update { it.copy(dolphin = updated) }
                        feedback.success()
                    }
                }
            )
        }
    }

    fun togglePauseBadKb() {
        if (_uiState.value.badKbRun.phase == DuckyRunPhase.WAIT_BUTTON) {
            waitForBtnDeferred?.complete(Unit)
            return
        }
        badKbPausedFlag = !badKbPausedFlag
    }

    fun stopBadKb() {
        badKbStopFlag = true
        badKbPausedFlag = false
        waitForBtnDeferred?.cancel()
        badKbJob?.cancel()
        badKb.releaseAll()
        _uiState.update {
            it.copy(badKbRun = DuckyRunStatus(DuckyRunPhase.IDLE, it.selectedPayload?.title.orEmpty(), it.selectedLayout))
        }
    }

    fun saveCustomBadUsbScript(fileName: String, content: String) {
        val clean = if (fileName.endsWith(".txt", true)) fileName else "$fileName.txt"
        archiveStore.saveTextFile(clean, content)
        refreshHardwareAndFiles()
    }

    // --- JavaScript Engine (mJS C NDK) ---

    fun runJsScript(script: JsFlipperScript) {
        feedback.clickOk()
        _uiState.update { it.copy(selectedJsScript = script, jsOutput = "Exécution mJS...") }
        viewModelScope.launch(Dispatchers.IO) {
            val out = if (FlipperNativeBridge.isLoaded()) {
                FlipperNativeBridge.nativeEvalJs(script.code).ifBlank { "(terminé sans sortie)" }
            } else {
                "Moteur mJS indisponible"
            }
            val updated = xpStore.addXp(10)
            _uiState.update { it.copy(jsOutput = out, dolphin = updated) }
        }
    }

    fun saveCustomJsScript(fileName: String, code: String) {
        val clean = if (fileName.endsWith(".js", true)) fileName else "$fileName.js"
        archiveStore.saveTextFile(clean, code)
        refreshHardwareAndFiles()
    }

    // --- LF RFID 125 kHz Key Builder (27 protocols in C NDK) ---

    fun createRfidKey(protocolName: String, hexData: String) {
        if (!FlipperNativeBridge.isLoaded()) return
        val content = FlipperNativeBridge.nativeBuildRfidFile(protocolName, hexData)
        if (!content.startsWith("ERROR|")) {
            val safeHex = hexData.replace(Regex("[^A-Fa-f0-9]"), "").take(10).ifBlank { "0000" }
            val fileName = "${protocolName}_$safeHex.rfid"
            archiveStore.saveTextFile(fileName, content)
            val updated = xpStore.addXp(10)
            _uiState.update { it.copy(rfidBuildResult = "Créé /ext/lfrfid/$fileName\n$content", dolphin = updated) }
            refreshHardwareAndFiles()
        } else {
            _uiState.update { it.copy(rfidBuildResult = content) }
        }
    }

    fun decodeRfidKey(protocolName: String, hexData: String) {
        val details = RfidFileAnalyzer.decodeWithNative(protocolName, hexData)
        _uiState.update { it.copy(rfidDecodeResult = details) }
    }

    fun analyzeSubGhzFile(file: FlipperStoredFile) {
        val raw = archiveStore.readTextFile(file.name, file.absolutePath)
        analyzeSubGhzText(raw, file.name)
    }

    fun analyzeSubGhzText(rawContent: String, sourceLabel: String = "Saisie") {
        val info = SubGhzAnalyzer.parse(rawContent)
        if (info == null) {
            _uiState.update {
                it.copy(
                    subGhzPreview = null,
                    subGhzFeedback = "Format .sub invalide ($sourceLabel). En-tête 'Filetype: Flipper SubGhz ...' attendu."
                )
            }
        } else {
            val updated = xpStore.addXp(5)
            _uiState.update {
                it.copy(
                    subGhzPreview = info,
                    subGhzFeedback = "Analysé : $sourceLabel",
                    dolphin = updated
                )
            }
        }
    }

    fun createSubGhzSampleFile(freqHz: Long, protocol: String, keyHex: String) {
        val content = SubGhzAnalyzer.buildKeyFile(frequencyHz = freqHz, protocol = protocol, keyHex = keyHex)
        val safeHex = keyHex.replace(Regex("[^A-Fa-f0-9]"), "").take(8).ifBlank { "0000" }
        val fileName = "${protocol}_$safeHex.sub"
        archiveStore.saveTextFile(fileName, content)
        val info = SubGhzAnalyzer.parse(content)
        _uiState.update {
            it.copy(
                subGhzPreview = info,
                subGhzFeedback = "Créé /ext/subghz/$fileName (TX physique : module CC1101 requis)"
            )
        }
        refreshHardwareAndFiles()
    }

    fun createIrSignalFile(fileName: String, signalName: String, protocol: String, addrHex: String, cmdHex: String) {
        val cleanFile = if (fileName.endsWith(".ir", true)) fileName else "$fileName.ir"
        val content = IrFileBuilder.buildParsedSignalFile(signalName, protocol, addrHex, cmdHex)
        archiveStore.saveTextFile(cleanFile, content)
        val updated = xpStore.addXp(10)
        _uiState.update {
            it.copy(
                irBuilderResult = "Créé /ext/infrared/$cleanFile\n$content",
                dolphin = updated
            )
        }
        refreshHardwareAndFiles()
    }

    // --- Infrared + Universal Sweep ---

    fun triggerIrButton(preset: IrButtonPreset) {
        feedback.clickOk()
        val timings = if (FlipperNativeBridge.isLoaded() && preset.protocol != "RAW") {
            FlipperNativeBridge.nativeEncodeInfraredTimings(preset.protocol, preset.address, preset.command)
        } else IntArray(0)

        val sentBuiltIn = if (irTx.hasBuiltInIr() && timings.isNotEmpty()) {
            irTx.transmitNative(38000, timings)
        } else false

        val attached = _uiState.value.usbDevices.firstOrNull { it.hasPermission }
        val msg = when {
            sentBuiltIn -> "${preset.label} émis (IR intégré)"
            attached != null -> {
                viewModelScope.launch {
                    val cmd = "ir tx ${preset.protocol} 0x${preset.address.toString(16)} 0x${preset.command.toString(16)}\r\n"
                    usbOtg.sendSerialCommand(attached.deviceName, cmd, _uiState.value.selectedBaudRate)
                }
                "${preset.label} envoyé via ${attached.productName}"
            }
            timings.isNotEmpty() -> "${preset.label} (${preset.protocol}) encodé • Module IR USB-C requis"
            else -> "${preset.label} prêt • Module IR USB-C requis"
        }

        _uiState.update { it.copy(lastIrFeedback = msg, flipperOs = it.flipperOs.copy(lastIrActionLabel = msg)) }
    }

    fun startOrStopIrSweep(preset: IrButtonPreset) {
        if (_uiState.value.irSweepActive) {
            irSweepJob?.cancel()
            _uiState.update { it.copy(irSweepActive = false, lastIrFeedback = "Balayage arrêté") }
            return
        }
        val variants = preset.variants
        if (variants.isEmpty()) return
        _uiState.update {
            it.copy(
                irSweepActive = true,
                irSweepIndex = 0,
                irSweepTotal = variants.size,
                lastIrFeedback = "Balayage universel ${preset.label} (1/${variants.size})..."
            )
        }
        irSweepJob = viewModelScope.launch(Dispatchers.IO) {
            for (i in variants.indices) {
                if (!_uiState.value.irSweepActive) break
                val v = variants[i]
                val timings = if (FlipperNativeBridge.isLoaded()) {
                    FlipperNativeBridge.nativeEncodeInfraredTimings(v.protocol, v.address, v.command)
                } else IntArray(0)
                if (irTx.hasBuiltInIr() && timings.isNotEmpty()) {
                    irTx.transmitNative(38000, timings)
                } else {
                    _uiState.value.usbDevices.firstOrNull { it.hasPermission }?.let { dev ->
                        usbOtg.sendSerialCommand(
                            dev.deviceName,
                            "ir tx ${v.protocol} 0x${v.address.toString(16)} 0x${v.command.toString(16)}\r\n",
                            _uiState.value.selectedBaudRate
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        irSweepIndex = i + 1,
                        lastIrFeedback = "${preset.label} : ${i + 1}/${variants.size} (${v.protocol})",
                        flipperOs = it.flipperOs.copy(lastIrActionLabel = "Sweep ${i + 1}/${variants.size} ${v.protocol}")
                    )
                }
                delay(280)
            }
            _uiState.update {
                it.copy(
                    irSweepActive = false,
                    lastIrFeedback = "Balayage terminé (${variants.size} codes)."
                )
            }
        }
    }

    // --- NFC ---

    fun handleNfcTagIntent(tag: Tag) {
        val scan = nfcHal.inspectTag(tag)
        onNfcScanned(scan)
    }

    fun toggleNfcReader(activity: Activity, enable: Boolean) {
        if (enable) {
            val started = nfcHal.startReaderMode(activity) { scan -> onNfcScanned(scan) }
            _uiState.update { it.copy(nfcReaderActive = started, nfcWriteArmed = false) }
        } else {
            nfcHal.stopReaderMode(activity)
            _uiState.update { it.copy(nfcReaderActive = false, nfcWriteArmed = false) }
        }
    }

    fun armNfcWrite(activity: Activity, request: NdefWriteRequest) {
        if (request.primaryValue.isBlank()) {
            _uiState.update { it.copy(nfcWriteStatus = "Saisis une valeur avant d'écrire.") }
            return
        }
        val started = nfcHal.startWriteMode(activity, request) { res ->
            res.onSuccess { msg ->
                feedback.success()
                val updated = xpStore.addXp(25)
                _uiState.update {
                    it.copy(
                        nfcWriteArmed = false,
                        nfcReaderActive = false,
                        nfcWriteStatus = "✅ $msg",
                        dolphin = updated
                    )
                }
            }.onFailure { err ->
                feedback.clickBack()
                _uiState.update {
                    it.copy(
                        nfcWriteArmed = false,
                        nfcReaderActive = false,
                        nfcWriteStatus = "❌ ${err.message ?: "Échec écriture NFC"}"
                    )
                }
            }
        }
        _uiState.update {
            it.copy(
                nfcWriteArmed = started,
                nfcReaderActive = false,
                nfcWriteStatus = if (started) "Prêt : approche un tag NDEF vierge ou réinscriptible..." else "NFC désactivé ou indisponible."
            )
        }
    }

    fun cancelNfcWrite(activity: Activity) {
        nfcHal.stopReaderMode(activity)
        _uiState.update { it.copy(nfcWriteArmed = false, nfcWriteStatus = "Écriture annulée.") }
    }

    private fun onNfcScanned(scan: NfcScanResult) {
        feedback.success()
        val filename = "NFC_${scan.uidHex.replace(" ", "")}.nfc"
        archiveStore.saveTextFile(filename, scan.flipperFileContent)
        val updated = xpStore.addXp(20)
        _uiState.update {
            it.copy(
                dolphin = updated,
                lastNfcScan = scan,
                archiveFiles = archiveStore.listFiles(),
                flipperOs = if (it.flipperOs.route == FlipperRoute.NFC_READING) {
                    it.flipperOs.copy(route = FlipperRoute.NFC_RESULT, statusBanner = "Badge sauvé !")
                } else it.flipperOs
            )
        }
    }

    // --- BLE ---

    fun toggleBleScan(enable: Boolean) {
        if (!enable) {
            bleHal.stopScan()
            _uiState.update { it.copy(bleScanning = false, bleStatus = "Scan arrêté") }
            return
        }
        val map = linkedMapOf<String, BleDeviceEntry>()
        val started = bleHal.startScan(
            onDevice = { entry ->
                map[entry.address] = entry
                val sorted = map.values.sortedByDescending { it.rssi }.take(40)
                _uiState.update { it.copy(bleDevices = sorted, bleStatus = "${sorted.size} appareil(s)") }
            },
            onError = { err -> _uiState.update { it.copy(bleScanning = false, bleStatus = err) } }
        )
        _uiState.update { it.copy(bleScanning = started, bleStatus = if (started) "Recherche Bluetooth..." else it.bleStatus) }
    }

    fun inspectBleGatt(address: String) {
        _uiState.update { it.copy(gattDetails = listOf("Connexion à $address...")) }
        bleHal.inspectGattServices(
            address,
            onResult = { svcs -> _uiState.update { it.copy(gattDetails = svcs) } },
            onError = { err -> _uiState.update { it.copy(gattDetails = listOf("Erreur : $err")) } }
        )
    }

    // --- UART / USB-C ---

    fun requestUsbPermission(deviceName: String) {
        usbOtg.requestPermission(deviceName)
        refreshHardwareAndFiles()
    }

    fun sendUartCommand(deviceName: String, command: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val baud = _uiState.value.selectedBaudRate
            val res = usbOtg.sendSerialCommand(deviceName, "$command\r\n", baud)
            _uiState.update {
                val entry = res.fold(
                    onSuccess = { out -> "> $command\n$out" },
                    onFailure = { err -> "USB: ${err.message}" }
                )
                it.copy(
                    usbDevices = usbOtg.listAttachedDevices(),
                    uartLog = (it.uartLog + "\n" + entry).trim().takeLast(2000)
                )
            }
        }
    }

    // --- Kali / Network ---

    fun runQuickKaliTool(action: String) {
        _uiState.update { it.copy(kaliQuickResult = "Analyse...") }
        viewModelScope.launch {
            val out = when (action) {
                "net" -> KaliEngine.executeTerminalCommand(ctx, "net-ifaces")
                "scan" -> KaliEngine.executeTerminalCommand(ctx, "portscan 127.0.0.1")
                "http" -> KaliEngine.executeTerminalCommand(ctx, "http-head https://example.com")
                "status" -> KaliEngine.executeTerminalCommand(ctx, "linux-status")
                else -> ""
            }
            _uiState.update { it.copy(kaliQuickResult = out) }
        }
    }

    fun openLinuxTerminal(): String = KaliEngine.launchAndroidLinuxTerminal(ctx).fold(
        onSuccess = { "Terminal Linux ouvert." },
        onFailure = { it.message ?: "Terminal Linux non activé." }
    )

    fun runKaliCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.equals("clear", true)) {
            _uiState.update { it.copy(terminalOutput = emptyList()) }
            return
        }
        _uiState.update {
            it.copy(terminalBusy = true, terminalOutput = (it.terminalOutput + "kali@flipper:~$ $trimmed").takeLast(120))
        }
        viewModelScope.launch {
            val out = KaliEngine.executeTerminalCommand(ctx, trimmed)
            _uiState.update { st ->
                st.copy(
                    terminalBusy = false,
                    terminalOutput = (st.terminalOutput + (if (out.isBlank()) emptyList() else out.lines())).takeLast(160)
                )
            }
        }
    }

    // --- Archive ---

    fun openFile(file: FlipperStoredFile) {
        val content = archiveStore.readTextFile(file.name, file.absolutePath)
        _uiState.update { it.copy(openedFileName = file.name, openedFilePath = file.absolutePath, openedFileContent = content) }
    }

    fun saveArchiveFile(fileName: String, content: String) {
        archiveStore.saveTextFile(fileName, content)
        refreshHardwareAndFiles()
    }

    fun deleteArchivedFile(file: FlipperStoredFile) {
        archiveStore.deleteFile(file.absolutePath)
        refreshHardwareAndFiles()
    }

    // --- Snake Game ---

    private fun startSnakeLoop() {
        snakeJob?.cancel()
        val hs = _uiState.value.dolphin.snakeHighScore
        _uiState.update { it.copy(snakeState = SnakeGameEngine.reset(hs)) }
        snakeJob = viewModelScope.launch {
            while (_uiState.value.flipperOs.route == FlipperRoute.SNAKE) {
                delay(180)
                val cur = _uiState.value.snakeState
                if (!cur.gameOver) {
                    val next = SnakeGameEngine.step(cur)
                    _uiState.update { it.copy(snakeState = next) }
                    if (next.score > cur.score) feedback.clickNav()
                    if (next.gameOver) {
                        val updated = xpStore.updateSnakeHighScore(next.score)
                        xpStore.addXp(next.score * 2)
                        _uiState.update { it.copy(dolphin = xpStore.load()) }
                    }
                }
            }
        }
    }

    // --- Physical Flipper D-Pad & Back Controls ---

    fun onFlipperUp(activity: Activity?) {
        feedback.clickNav()
        val os = _uiState.value.flipperOs
        when (os.route) {
            FlipperRoute.DESKTOP -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.PASSPORT)) }
            FlipperRoute.MAIN_MENU -> {
                val cols = if (os.menuStyle == FirmwareMenuStyle.GRID) 3 else 1
                val next = (os.mainMenuIndex - cols + FLIPPER_MENU_ITEMS.size) % FLIPPER_MENU_ITEMS.size
                _uiState.update { it.copy(flipperOs = os.copy(mainMenuIndex = next)) }
            }
            FlipperRoute.SNAKE -> _uiState.update { it.copy(snakeState = SnakeGameEngine.changeDirection(it.snakeState, SnakeDir.UP)) }
            FlipperRoute.HID_REMOTE -> {
                when (os.hidSubMode) {
                    0 -> sendHidConsumer(0x00E9) // Vol+
                    1 -> sendHidKey(0, 0x52) // Up
                    2 -> sendHidKey(0, 0x52) // Up / prev short
                    else -> toggleMouseJiggler()
                }
            }
            FlipperRoute.IR_REMOTE -> {
                val cat = _uiState.value.irCategories.getOrNull(os.selectedIrCategoryIndex)
                val btn = cat?.buttons?.firstOrNull { it.signalName.equals("Vol_up", true) } ?: cat?.buttons?.getOrNull(1)
                if (btn != null) triggerIrButton(btn)
            }
            else -> {
                val size = currentFlipperListSize()
                if (size > 0) _uiState.update { it.copy(flipperOs = os.copy(listIndex = (os.listIndex - 1 + size) % size)) }
            }
        }
    }

    fun onFlipperDown(activity: Activity?) {
        feedback.clickNav()
        val os = _uiState.value.flipperOs
        when (os.route) {
            FlipperRoute.DESKTOP -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.ARCHIVE_LIST, listIndex = 0)) }
            FlipperRoute.MAIN_MENU -> {
                val cols = if (os.menuStyle == FirmwareMenuStyle.GRID) 3 else 1
                val next = (os.mainMenuIndex + cols) % FLIPPER_MENU_ITEMS.size
                _uiState.update { it.copy(flipperOs = os.copy(mainMenuIndex = next)) }
            }
            FlipperRoute.SNAKE -> _uiState.update { it.copy(snakeState = SnakeGameEngine.changeDirection(it.snakeState, SnakeDir.DOWN)) }
            FlipperRoute.HID_REMOTE -> {
                when (os.hidSubMode) {
                    0 -> sendHidConsumer(0x00EA) // Vol-
                    1 -> sendHidKey(0, 0x51) // Down
                    2 -> sendHidKey(0, 0x51) // Down / next short
                    else -> toggleMouseJiggler()
                }
            }
            FlipperRoute.IR_REMOTE -> {
                val cat = _uiState.value.irCategories.getOrNull(os.selectedIrCategoryIndex)
                val btn = cat?.buttons?.firstOrNull { it.signalName.equals("Vol_dn", true) } ?: cat?.buttons?.getOrNull(2)
                if (btn != null) triggerIrButton(btn)
            }
            else -> {
                val size = currentFlipperListSize()
                if (size > 0) _uiState.update { it.copy(flipperOs = os.copy(listIndex = (os.listIndex + 1) % size)) }
            }
        }
    }

    fun onFlipperLeft(activity: Activity?) {
        feedback.clickNav()
        val os = _uiState.value.flipperOs
        when (os.route) {
            FlipperRoute.DESKTOP -> _uiState.update { it.copy(flipperOs = os.copy(dolphinIndex = (os.dolphinIndex - 1 + DOLPHIN_FOLDERS.size) % DOLPHIN_FOLDERS.size)) }
            FlipperRoute.MAIN_MENU -> {
                if (os.menuStyle == FirmwareMenuStyle.GRID) {
                    val next = (os.mainMenuIndex - 1 + FLIPPER_MENU_ITEMS.size) % FLIPPER_MENU_ITEMS.size
                    _uiState.update { it.copy(flipperOs = os.copy(mainMenuIndex = next)) }
                } else {
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.DESKTOP)) }
                }
            }
            FlipperRoute.SNAKE -> _uiState.update { it.copy(snakeState = SnakeGameEngine.changeDirection(it.snakeState, SnakeDir.LEFT)) }
            FlipperRoute.HID_REMOTE -> _uiState.update { it.copy(flipperOs = os.copy(hidSubMode = (os.hidSubMode + 3) % 4)) }
            FlipperRoute.BADUSB_RUN -> {
                val idx = FlipperAssetsRepo.SUPPORTED_LAYOUTS.indexOf(_uiState.value.selectedLayout).coerceAtLeast(0)
                selectKeyboardLayout(FlipperAssetsRepo.SUPPORTED_LAYOUTS[(idx + 1) % FlipperAssetsRepo.SUPPORTED_LAYOUTS.size])
            }
            FlipperRoute.IR_REMOTE -> {
                val cat = _uiState.value.irCategories.getOrNull(os.selectedIrCategoryIndex)
                val btn = cat?.buttons?.firstOrNull { it.signalName.equals("Ch_prev", true) || it.signalName.equals("Mute", true) } ?: cat?.buttons?.getOrNull(3)
                if (btn != null) triggerIrButton(btn)
            }
            else -> Unit
        }
    }

    fun onFlipperRight(activity: Activity?) {
        feedback.clickNav()
        val os = _uiState.value.flipperOs
        when (os.route) {
            FlipperRoute.DESKTOP -> _uiState.update { it.copy(flipperOs = os.copy(dolphinIndex = (os.dolphinIndex + 1) % DOLPHIN_FOLDERS.size)) }
            FlipperRoute.MAIN_MENU -> {
                if (os.menuStyle == FirmwareMenuStyle.GRID) {
                    val next = (os.mainMenuIndex + 1) % FLIPPER_MENU_ITEMS.size
                    _uiState.update { it.copy(flipperOs = os.copy(mainMenuIndex = next)) }
                }
            }
            FlipperRoute.SNAKE -> _uiState.update { it.copy(snakeState = SnakeGameEngine.changeDirection(it.snakeState, SnakeDir.RIGHT)) }
            FlipperRoute.HID_REMOTE -> _uiState.update { it.copy(flipperOs = os.copy(hidSubMode = (os.hidSubMode + 1) % 4)) }
            FlipperRoute.BADUSB_RUN -> {
                badKb.refreshStatus()
                _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.BADUSB_BT_HOSTS, listIndex = 0)) }
            }
            FlipperRoute.IR_REMOTE -> {
                val cat = _uiState.value.irCategories.getOrNull(os.selectedIrCategoryIndex)
                val btn = cat?.buttons?.firstOrNull { it.signalName.equals("Ch_next", true) } ?: cat?.buttons?.getOrNull(4)
                if (btn != null) triggerIrButton(btn)
            }
            FlipperRoute.NFC_RESULT -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.NFC_HCE)) }
            else -> Unit
        }
    }

    fun onFlipperOk(
        activity: Activity?,
        onRequestBlePermissions: () -> Unit,
        onMakeBtDiscoverable: () -> Unit,
        onPickFirmwareFile: () -> Unit
    ) {
        feedback.clickOk()
        val st = _uiState.value
        val os = st.flipperOs

        when (os.route) {
            FlipperRoute.DESKTOP, FlipperRoute.PASSPORT -> {
                _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.MAIN_MENU)) }
            }
            FlipperRoute.MAIN_MENU -> {
                val item = FLIPPER_MENU_ITEMS[os.mainMenuIndex]
                if (item.route == FlipperRoute.BADUSB_LIST || item.route == FlipperRoute.HID_REMOTE || item.route == FlipperRoute.BLE_RADAR) {
                    onRequestBlePermissions()
                    badKb.refreshStatus()
                }
                _uiState.update { it.copy(flipperOs = os.copy(route = item.route, listIndex = 0, statusBanner = "")) }
                if (item.route == FlipperRoute.SNAKE) startSnakeLoop()
            }
            FlipperRoute.BADUSB_LIST -> {
                val payload = st.badUsbPayloads.getOrNull(os.listIndex) ?: return
                _uiState.update { it.copy(selectedPayload = payload, flipperOs = os.copy(route = FlipperRoute.BADUSB_RUN)) }
            }
            FlipperRoute.BADUSB_RUN -> {
                onRequestBlePermissions()
                badKb.refreshStatus()
                if (!st.badKbConn.isConnected) {
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.BADUSB_BT_HOSTS, listIndex = 0)) }
                } else startOrStopBadKb(st.selectedPayload)
            }
            FlipperRoute.BADUSB_BT_HOSTS -> {
                if (os.listIndex == 0) onMakeBtDiscoverable()
                else st.badKbConn.pairedHosts.getOrNull(os.listIndex - 1)?.let {
                    connectBadKbHost(it.address)
                    _uiState.update { cur -> cur.copy(flipperOs = os.copy(route = FlipperRoute.BADUSB_RUN)) }
                }
            }
            FlipperRoute.HID_REMOTE -> {
                onRequestBlePermissions()
                badKb.refreshStatus()
                if (!st.badKbConn.isConnected) {
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.BADUSB_BT_HOSTS, listIndex = 0)) }
                } else {
                    when (os.hidSubMode) {
                        0 -> sendHidConsumer(0x00CD) // Play/Pause
                        1 -> sendHidKey(0, 0x3E) // F5 Start slideshow
                        2 -> { sendHidMouseClick(1); } // Tap / Like
                        else -> toggleMouseJiggler()
                    }
                }
            }
            FlipperRoute.NFC_MENU -> when (os.listIndex) {
                0 -> {
                    if (activity != null) toggleNfcReader(activity, true)
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.NFC_READING)) }
                }
                1 -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.NFC_HCE)) }
                else -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.NFC_SAVED, listIndex = 0)) }
            }
            FlipperRoute.NFC_READING -> { if (activity != null) toggleNfcReader(activity, true) }
            FlipperRoute.NFC_RESULT -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.NFC_HCE)) }
            FlipperRoute.NFC_SAVED -> st.archiveFiles.filter { it.extension == "nfc" }.getOrNull(os.listIndex)?.let { previewFileInLcd(it) }
            FlipperRoute.IR_MENU -> {
                if (os.listIndex < st.irCategories.size) {
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.IR_REMOTE, selectedIrCategoryIndex = os.listIndex, lastIrActionLabel = "")) }
                } else {
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.IR_SAVED, listIndex = 0)) }
                }
            }
            FlipperRoute.IR_REMOTE -> {
                val cat = st.irCategories.getOrNull(os.selectedIrCategoryIndex)
                val power = cat?.buttons?.firstOrNull { it.signalName.equals("Power", true) } ?: cat?.buttons?.firstOrNull()
                if (power != null) triggerIrButton(power)
            }
            FlipperRoute.IR_SAVED -> st.archiveFiles.filter { it.extension == "ir" }.getOrNull(os.listIndex)?.let { previewFileInLcd(it) }
            FlipperRoute.SUBGHZ_MENU -> st.archiveFiles.filter { it.extension == "sub" }.getOrNull(os.listIndex)?.let { previewFileInLcd(it) }
            FlipperRoute.RFID_MENU -> {
                if (os.listIndex == 0) _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.RFID_PROTOCOLS, listIndex = 0)) }
                else st.archiveFiles.filter { it.extension == "rfid" }.getOrNull(os.listIndex - 1)?.let { previewFileInLcd(it) }
            }
            FlipperRoute.RFID_PROTOCOLS -> {
                st.rfidProtocols.getOrNull(os.listIndex)?.let { (proto, _, sz) ->
                    val defaultHex = "01".repeat(sz.coerceIn(1, 8))
                    createRfidKey(proto, defaultHex)
                    _uiState.update { cur -> cur.copy(flipperOs = os.copy(statusBanner = "Clé $proto créée")) }
                }
            }
            FlipperRoute.JS_LIST -> {
                st.jsScripts.getOrNull(os.listIndex)?.let { sc ->
                    runJsScript(sc)
                    _uiState.update { cur -> cur.copy(flipperOs = os.copy(route = FlipperRoute.JS_RUN)) }
                }
            }
            FlipperRoute.BLE_RADAR -> { onRequestBlePermissions(); toggleBleScan(!st.bleScanning) }
            FlipperRoute.KALI_MENU -> when (os.listIndex) {
                0 -> runKaliIntoLcd("Mon IP & Wi-Fi", "net-ifaces")
                1 -> runKaliIntoLcd("Scan Ports locaux", "portscan 127.0.0.1")
                2 -> runKaliIntoLcd("Test HTTPS", "http-head https://example.com")
                3 -> {
                    val msg = openLinuxTerminal()
                    _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.KALI_RESULT, kaliScreenTitle = "Terminal Linux", kaliScreenLines = listOf(msg))) }
                }
                else -> _uiState.update { it.copy(displayMode = AppDisplayMode.SIMPLE, simpleTab = SimpleTab.KALI) }
            }
            FlipperRoute.GPIO_UART -> {
                st.usbDevices.getOrNull(os.listIndex)?.let { dev ->
                    if (!dev.hasPermission) requestUsbPermission(dev.deviceName)
                    else sendUartCommand(dev.deviceName, "device_info")
                } ?: refreshHardwareAndFiles()
            }
            FlipperRoute.FIRMWARES -> {
                if (os.listIndex == 0) onPickFirmwareFile()
                else st.installedFirmwares.getOrNull(os.listIndex - 1)?.let { activateFirmware(it) }
            }
            FlipperRoute.ARCHIVE_LIST -> st.archiveFiles.getOrNull(os.listIndex)?.let { previewFileInLcd(it) }
            FlipperRoute.SNAKE -> {
                if (st.snakeState.gameOver) {
                    _uiState.update { it.copy(snakeState = SnakeGameEngine.reset(it.dolphin.snakeHighScore)) }
                }
            }
            FlipperRoute.SETTINGS -> when (os.listIndex) {
                0 -> {
                    val idx = FlipperAssetsRepo.SUPPORTED_LAYOUTS.indexOf(st.selectedLayout).coerceAtLeast(0)
                    selectKeyboardLayout(FlipperAssetsRepo.SUPPORTED_LAYOUTS[(idx + 1) % FlipperAssetsRepo.SUPPORTED_LAYOUTS.size])
                }
                1 -> setMenuStyle(if (os.menuStyle == FirmwareMenuStyle.LIST) FirmwareMenuStyle.GRID else FirmwareMenuStyle.LIST)
                2 -> {
                    val next = FlipperShellStyle.entries[(FlipperShellStyle.entries.indexOf(os.shellStyle) + 1) % FlipperShellStyle.entries.size]
                    setShellStyle(next)
                }
                3 -> {
                    val next = FlipperLcdTheme.entries[(FlipperLcdTheme.entries.indexOf(os.lcdTheme) + 1) % FlipperLcdTheme.entries.size]
                    _uiState.update { it.copy(flipperOs = os.copy(lcdTheme = next)) }
                }
                4 -> {
                    val next = !os.soundEnabled
                    feedback.soundEnabled = next
                    _uiState.update { it.copy(flipperOs = os.copy(soundEnabled = next)) }
                }
                5 -> {
                    val next = !os.hapticsEnabled
                    feedback.hapticsEnabled = next
                    _uiState.update { it.copy(flipperOs = os.copy(hapticsEnabled = next)) }
                }
                6 -> _uiState.update { it.copy(flipperOs = os.copy(route = FlipperRoute.ABOUT)) }
                else -> _uiState.update { it.copy(displayMode = AppDisplayMode.SIMPLE) }
            }
            else -> Unit
        }
    }

    fun onFlipperBack(activity: Activity?) {
        feedback.clickBack()
        val os = _uiState.value.flipperOs
        if (os.route == FlipperRoute.NFC_READING && activity != null) toggleNfcReader(activity, false)
        if (os.route == FlipperRoute.SNAKE) snakeJob?.cancel()
        if (os.route == FlipperRoute.HID_REMOTE) stopJiggler()
        if (os.route == FlipperRoute.UPDATING && _uiState.value.installProgress.active) return

        val target = when (os.route) {
            FlipperRoute.DESKTOP, FlipperRoute.PASSPORT, FlipperRoute.MAIN_MENU -> FlipperRoute.DESKTOP
            FlipperRoute.BADUSB_RUN -> FlipperRoute.BADUSB_LIST
            FlipperRoute.BADUSB_BT_HOSTS -> FlipperRoute.BADUSB_RUN
            FlipperRoute.NFC_READING, FlipperRoute.NFC_RESULT, FlipperRoute.NFC_HCE, FlipperRoute.NFC_SAVED -> FlipperRoute.NFC_MENU
            FlipperRoute.IR_REMOTE, FlipperRoute.IR_SWEEP, FlipperRoute.IR_SAVED -> FlipperRoute.IR_MENU
            FlipperRoute.RFID_PROTOCOLS -> FlipperRoute.RFID_MENU
            FlipperRoute.JS_RUN -> FlipperRoute.JS_LIST
            FlipperRoute.KALI_RESULT -> FlipperRoute.KALI_MENU
            FlipperRoute.FILE_PREVIEW -> FlipperRoute.ARCHIVE_LIST
            FlipperRoute.ABOUT -> FlipperRoute.SETTINGS
            else -> FlipperRoute.MAIN_MENU
        }
        _uiState.update { it.copy(flipperOs = os.copy(route = target, listIndex = 0, statusBanner = "")) }
    }

    private fun runKaliIntoLcd(title: String, cmd: String) {
        _uiState.update { it.copy(flipperOs = it.flipperOs.copy(route = FlipperRoute.KALI_RESULT, kaliScreenTitle = title, kaliScreenLines = listOf("Exécution..."))) }
        viewModelScope.launch {
            val out = KaliEngine.executeTerminalCommand(ctx, cmd)
            _uiState.update { it.copy(flipperOs = it.flipperOs.copy(kaliScreenLines = out.lines().take(6))) }
        }
    }

    private fun previewFileInLcd(file: FlipperStoredFile) {
        val lines = archiveStore.readTextFile(file.name, file.absolutePath).lines().filter { it.isNotBlank() }.take(5)
        _uiState.update {
            it.copy(flipperOs = it.flipperOs.copy(route = FlipperRoute.FILE_PREVIEW, previewTitle = file.name, previewLines = lines.ifEmpty { listOf("(fichier vide)") }))
        }
    }

    private fun currentFlipperListSize(): Int {
        val st = _uiState.value
        return when (st.flipperOs.route) {
            FlipperRoute.BADUSB_LIST -> st.badUsbPayloads.size
            FlipperRoute.BADUSB_BT_HOSTS -> 1 + st.badKbConn.pairedHosts.size
            FlipperRoute.NFC_MENU -> 3
            FlipperRoute.NFC_SAVED -> st.archiveFiles.count { it.extension == "nfc" }
            FlipperRoute.IR_MENU -> st.irCategories.size + 1
            FlipperRoute.IR_SAVED -> st.archiveFiles.count { it.extension == "ir" }
            FlipperRoute.SUBGHZ_MENU -> st.archiveFiles.count { it.extension == "sub" }
            FlipperRoute.RFID_MENU -> 1 + st.archiveFiles.count { it.extension == "rfid" }
            FlipperRoute.RFID_PROTOCOLS -> st.rfidProtocols.size
            FlipperRoute.JS_LIST -> st.jsScripts.size
            FlipperRoute.BLE_RADAR -> st.bleDevices.size
            FlipperRoute.KALI_MENU -> 5
            FlipperRoute.GPIO_UART -> st.usbDevices.size
            FlipperRoute.FIRMWARES -> 1 + st.installedFirmwares.size
            FlipperRoute.ARCHIVE_LIST -> st.archiveFiles.size
            FlipperRoute.SETTINGS -> 8
            else -> 0
        }
    }

    override fun onCleared() {
        badKbStopFlag = true
        badKbJob?.cancel()
        irSweepJob?.cancel()
        snakeJob?.cancel()
        stopJiggler()
        badKb.shutdown()
        bleHal.stopScan()
        bleHal.closeGatt()
        super.onCleared()
    }
}
