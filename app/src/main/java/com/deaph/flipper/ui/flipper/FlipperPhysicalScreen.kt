package com.deaph.flipper.ui.flipper

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deaph.flipper.badusb.DuckyRunPhase
import com.deaph.flipper.firmware.FirmwareMenuStyle
import com.deaph.flipper.hal.FlipperHceService
import com.deaph.flipper.viewmodel.AppDisplayMode
import com.deaph.flipper.viewmodel.DeaphUiState
import com.deaph.flipper.viewmodel.FlipperLcdTheme
import com.deaph.flipper.viewmodel.FlipperRoute
import com.deaph.flipper.viewmodel.FlipperShellStyle
import com.deaph.flipper.viewmodel.FlipperViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BezelDark = Color(0xFF1A1E26)
private val FlipperOrangeAccent = Color(0xFFFF7A00)

private data class ShellPalette(
    val bodyBrush: List<Color>,
    val border: Color,
    val label: Color,
    val buttonBg: Color,
    val buttonIcon: Color
)

private fun paletteFor(style: FlipperShellStyle): ShellPalette = when (style) {
    FlipperShellStyle.WHITE -> ShellPalette(
        bodyBrush = listOf(Color(0xFFF6F7FA), Color(0xFFECEEF2), Color(0xFFDDE1E8)),
        border = Color(0xFFC5CBD6),
        label = Color(0xFF333B48),
        buttonBg = Color(0xFFECEEF2),
        buttonIcon = Color(0xFF2B3340)
    )
    FlipperShellStyle.BLACK -> ShellPalette(
        bodyBrush = listOf(Color(0xFF2D3138), Color(0xFF1E2228), Color(0xFF14171C)),
        border = Color(0xFF424854),
        label = Color(0xFFD0D6E0),
        buttonBg = Color(0xFF262A32),
        buttonIcon = Color(0xFFE5ECF4)
    )
    FlipperShellStyle.TRANSPARENT -> ShellPalette(
        bodyBrush = listOf(Color(0x88384252), Color(0xAA1E2530), Color(0xCC12171E)),
        border = Color(0xFF6B7C93),
        label = Color(0xFFCBD5E1),
        buttonBg = Color(0xCC242C38),
        buttonIcon = Color(0xFFF1F5F9)
    )
    FlipperShellStyle.AMBER -> ShellPalette(
        bodyBrush = listOf(Color(0xD9F59E0B), Color(0xCCA8550A), Color(0xE65C2804)),
        border = Color(0xFFFBBF24),
        label = Color(0xFFFFEDD5),
        buttonBg = Color(0xCC4A2005),
        buttonIcon = Color(0xFFFFEDD5)
    )
    FlipperShellStyle.SLATE -> ShellPalette(
        bodyBrush = listOf(Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B)),
        border = Color(0xFF64748B),
        label = Color(0xFFE2E8F0),
        buttonBg = Color(0xFF283548),
        buttonIcon = Color(0xFFF1F5F9)
    )
}

@Composable
fun FlipperPhysicalScreen(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onRequestBlePermissions: () -> Unit,
    onMakeBtDiscoverable: () -> Unit,
    onPickFirmwareFile: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val os = state.flipperOs
    val shell = paletteFor(os.shellStyle)

    val lcdBg = when (os.lcdTheme) {
        FlipperLcdTheme.ORANGE -> Color(0xFFFF8C00)
        FlipperLcdTheme.MATRIX_GREEN -> Color(0xFF4ADE80)
        FlipperLcdTheme.CYBER_CYAN -> Color(0xFF38BDF8)
    }
    val lcdInk = Color(0xFF120900)

    val ledColor = when {
        state.nfcReaderActive || state.bleScanning || os.route == FlipperRoute.UPDATING -> Color(0xFF38BDF8)
        state.badKbRun.phase == DuckyRunPhase.RUNNING || state.badKbRun.phase == DuckyRunPhase.DELAY || os.jigglerActive -> Color(0xFF22C55E)
        state.badKbRun.phase == DuckyRunPhase.ERROR -> Color(0xFFEF4444)
        state.badKbConn.isConnected -> Color(0xFF22C55E)
        else -> FlipperOrangeAccent
    }

    var animTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(360)
            animTick = (animTick + 1) % 1000
        }
    }

    val onOkClick = {
        viewModel.onFlipperOk(activity, onRequestBlePermissions, onMakeBtDiscoverable, onPickFirmwareFile)
    }

    if (isLandscape) {
        // --- 1:1 AUTHENTIC HORIZONTAL FLIPPER ZERO PHYSICAL CHASSIS ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF07090D))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val chassisW = minOf(maxWidth, maxHeight * 2.15f)
                val chassisH = minOf(maxHeight, chassisW / 2.02f)

                Column(
                    modifier = Modifier
                        .width(chassisW)
                        .height(chassisH),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top GPIO 18-pin header strip silhouette
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(10.dp)
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        repeat(10) {
                            Box(
                                modifier = Modifier
                                    .size(width = 7.dp, height = 6.dp)
                                    .background(Color(0xFF2B303A), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .border(0.6.dp, Color(0xFF566070), RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            )
                        }
                    }

                    // Main sculpted horizontal Flipper body
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .shadow(16.dp, RoundedCornerShape(34.dp))
                            .background(Brush.verticalGradient(shell.bodyBrush), RoundedCornerShape(34.dp))
                            .border(2.5.dp, shell.border, RoundedCornerShape(34.dp))
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // LEFT HALF: Brand header + Dark Bezel + 2:1 LCD
                        Column(
                            modifier = Modifier.weight(1.38f).fillMaxHeight(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FLIPPER",
                                    color = shell.label,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    letterSpacing = 2.2.sp
                                )
                                Text(
                                    text = state.activeFirmware.name.take(18),
                                    color = shell.label.copy(alpha = 0.72f),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            FlipperLcdBezel(
                                state = state,
                                animTick = animTick,
                                lcdBg = lcdBg,
                                lcdInk = lcdInk,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusHintFor(state),
                                    color = shell.label.copy(alpha = 0.72f),
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                // Subtle quick toggle to Simple Mode
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.setDisplayMode(AppDisplayMode.SIMPLE) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.ViewAgenda, contentDescription = "Mode Simple", tint = FlipperOrangeAccent, modifier = Modifier.size(13.dp))
                                    Text("Simple", color = FlipperOrangeAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // CENTER LED + RIGHT CONTROLS: Authentic Flipper D-Pad + Return
                        Column(
                            modifier = Modifier.weight(1.0f).fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.End
                        ) {
                            // Glowing LED indicator on upper side
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(ledColor, CircleShape)
                                        .border(1.2.dp, Color(0x55000000), CircleShape)
                                )
                                Text(
                                    text = "DEAPH",
                                    color = shell.label.copy(alpha = 0.55f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    letterSpacing = 1.6.sp
                                )
                            }

                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                val dpadSize = minOf(chassisH * 0.66f, 200.dp)
                                FlipperDPad(
                                    size = dpadSize,
                                    shell = shell,
                                    onUp = { viewModel.onFlipperUp(activity) },
                                    onDown = { viewModel.onFlipperDown(activity) },
                                    onLeft = { viewModel.onFlipperLeft(activity) },
                                    onRight = { viewModel.onFlipperRight(activity) },
                                    onOk = onOkClick
                                )

                                // Return button tucked at bottom-right corner just like physical Flipper Zero
                                Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 0.dp)) {
                                    PhysicalRoundButton(
                                        size = (dpadSize * 0.30f).coerceAtLeast(52.dp),
                                        containerColor = shell.buttonBg,
                                        borderColor = shell.border,
                                        onClick = { viewModel.onFlipperBack(activity) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                                            contentDescription = "Retour",
                                            tint = FlipperOrangeAccent,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // --- PORTRAIT MODE ---
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(shell.bodyBrush), RoundedCornerShape(28.dp))
                    .border(2.dp, shell.border, RoundedCornerShape(28.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(ledColor, CircleShape)
                                .border(1.dp, Color(0x44000000), CircleShape)
                        )
                        Text(
                            text = "FLIPPER",
                            color = shell.label,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            letterSpacing = 2.sp
                        )
                    }
                    Text(
                        text = state.activeFirmware.name.take(20),
                        color = shell.label.copy(alpha = 0.72f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(8.dp))
                FlipperLcdBezel(
                    state = state,
                    animTick = animTick,
                    lcdBg = lcdBg,
                    lcdInk = lcdInk,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val padSize = minOf(maxWidth * 0.62f, 224.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlipperDPad(
                            size = padSize,
                            shell = shell,
                            onUp = { viewModel.onFlipperUp(activity) },
                            onDown = { viewModel.onFlipperDown(activity) },
                            onLeft = { viewModel.onFlipperLeft(activity) },
                            onRight = { viewModel.onFlipperRight(activity) },
                            onOk = onOkClick
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PhysicalRoundButton(
                                size = 76.dp,
                                containerColor = shell.buttonBg,
                                borderColor = shell.border,
                                onClick = { viewModel.onFlipperBack(activity) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                                    contentDescription = "Retour",
                                    tint = FlipperOrangeAccent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "RETOUR",
                                color = Color(0xFF8B9AB0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Text(
                    text = statusHintFor(state),
                    color = Color(0xFF9FB0C7),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun statusHintFor(state: DeaphUiState): String = when (state.flipperOs.route) {
    FlipperRoute.DESKTOP -> "OK:Menu • ◀▶:Anim • ▲:XP • ▼:SD"
    FlipperRoute.MAIN_MENU -> "▲ ▼ ◀ ▶ : Choisir • OK : Ouvrir • ↩ : Accueil"
    FlipperRoute.BADUSB_RUN -> "OK : Run/Stop • ◀ : Clavier (${state.selectedLayout}) • ▶ : PC BT"
    FlipperRoute.HID_REMOTE -> "◀▶ : Changer mode • ▲▼● : Contrôler le PC"
    FlipperRoute.IR_REMOTE -> "OK : Power • ▲▼ : Vol +/- • ◀▶ : Ch -/+"
    FlipperRoute.SNAKE -> "D-Pad : Diriger • OK : Rejouer • ↩ : Quitter"
    else -> "▲ ▼ : Naviguer • OK : Valider • ↩ : Retour"
}

@Composable
private fun FlipperLcdBezel(
    state: DeaphUiState,
    animTick: Int,
    lcdBg: Color,
    lcdInk: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(BezelDark, RoundedCornerShape(18.dp))
            .border(2.dp, Color(0xFF2D3340), RoundedCornerShape(18.dp))
            .padding(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.0f)
                .clip(RoundedCornerShape(8.dp))
                .background(lcdBg)
                .border(1.5.dp, Color(0x55000000), RoundedCornerShape(8.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 64
                val rows = 32
                val dx = size.width / cols
                val dy = size.height / rows
                val lineColor = Color(0x0D000000)
                for (c in 1 until cols) drawLine(lineColor, Offset(c * dx, 0f), Offset(c * dx, size.height), strokeWidth = 0.8f)
                for (r in 1 until rows) drawLine(lineColor, Offset(0f, r * dy), Offset(size.width, r * dy), strokeWidth = 0.8f)
            }

            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 5.dp)) {
                FlipperLcdStatusBar(state = state, ink = lcdInk, bg = lcdBg)
                Spacer(Modifier.height(3.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    FlipperLcdContent(state = state, animTick = animTick, ink = lcdInk, bg = lcdBg)
                }
            }
        }
    }
}

@Composable
private fun FlipperLcdStatusBar(state: DeaphUiState, ink: Color, bg: Color) {
    val timeText = remember(state.flipperOs.route, state.badKbRun.elapsedMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val battPct = (state.deviceReport?.batteryPercent ?: 85).coerceIn(0, 100)

    Row(
        modifier = Modifier.fillMaxWidth().height(18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FlipperSpriteIcon("flipper/icons/status/SDcardMounted_11x8.png", ink, 16.dp)
            if (state.badKbConn.isConnected) FlipperSpriteIcon("flipper/icons/status/Bluetooth_Connected_16x8.png", ink, 20.dp)
            else if (state.badKbConn.bluetoothEnabled) FlipperSpriteIcon("flipper/icons/status/Bluetooth_Idle_5x8.png", ink, 10.dp)
            if (state.usbDevices.isNotEmpty()) FlipperSpriteIcon("flipper/icons/status/Exp_module_connected_12x8.png", ink, 16.dp)
            if (state.nfcReaderActive) {
                Text("NFC", color = bg, fontSize = 9.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.background(ink, RoundedCornerShape(3.dp)).padding(horizontal = 3.dp))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(timeText, color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.border(1.5.dp, ink, RoundedCornerShape(2.dp)).padding(1.5.dp)
            ) {
                val bars = ((battPct + 12) / 25).coerceIn(1, 4)
                for (i in 1..4) {
                    Box(modifier = Modifier.width(3.dp).height(7.dp).background(if (i <= bars) ink else Color.Transparent))
                    if (i < 4) Spacer(Modifier.width(1.dp))
                }
            }
        }
    }
}

@Composable
private fun FlipperLcdContent(state: DeaphUiState, animTick: Int, ink: Color, bg: Color) {
    val context = LocalContext.current
    val os = state.flipperOs
    val hceLogs by FlipperHceService.logs.collectAsState()

    when (os.route) {
        FlipperRoute.DESKTOP -> {
            val customBm = remember(state.activeFirmware.rootDirPath, animTick) {
                if (!state.activeFirmware.isBuiltIn && state.activeFirmware.dolphinCount > 0) {
                    FlipperSpriteLoader.loadCustomBmFrame(state.activeFirmware.rootDirPath, animTick)
                } else null
            }
            val folder = FlipperViewModel.DOLPHIN_FOLDERS[os.dolphinIndex % FlipperViewModel.DOLPHIN_FOLDERS.size]
            val frameIdx = animTick % 4
            val spritePath = remember(folder, frameIdx) {
                val c = "flipper/dolphin/$folder/frame_$frameIdx.png"
                if (runCatching { context.assets.open(c).close() }.isSuccess) c else "flipper/dolphin/$folder/frame_0.png"
            }
            val bmp = customBm ?: remember(spritePath) { FlipperSpriteLoader.loadMonochromeSprite(context, spritePath) }
            val bubbleText = when {
                os.statusBanner.isNotBlank() -> os.statusBanner
                state.badKbConn.isConnected -> "BT HID prêt"
                state.usbDevices.isNotEmpty() -> "Module USB OK"
                else -> "L${state.dolphin.level} • OK = Menu"
            }
            Box(modifier = Modifier.fillMaxSize()) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Dolphin",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        colorFilter = ColorFilter.tint(ink, BlendMode.SrcIn)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(bg.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
                        .border(1.5.dp, ink, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(bubbleText, color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }
        }

        FlipperRoute.PASSPORT -> {
            val d = state.dolphin
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FlipperSpriteIcon("flipper/dolphin/L1_Waves_128x50/frame_0.png", ink, 70.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(d.name.uppercase(), color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text("Lvl ${d.level} • ${d.mood}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("XP: ${d.xp}/${d.nextLevelXp}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("FW: ${state.activeFirmware.name.take(14)}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("Snake Max: ${d.snakeHighScore}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }

        FlipperRoute.MAIN_MENU -> {
            val items = FlipperViewModel.FLIPPER_MENU_ITEMS
            val sel = os.mainMenuIndex.coerceIn(0, items.lastIndex)

            if (os.menuStyle == FirmwareMenuStyle.GRID) {
                // Momentum / Custom Firmware 3x2 icon grid
                val pageSize = 6
                val pageStart = (sel / pageSize) * pageSize
                val slice = items.subList(pageStart, minOf(pageStart + pageSize, items.size))
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        slice.take(3).forEachIndexed { local, item ->
                            GridMenuCell(item.title, item.iconFolder, pageStart + local == sel, animTick, ink, bg, Modifier.weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        slice.drop(3).forEachIndexed { local, item ->
                            GridMenuCell(item.title, item.iconFolder, pageStart + 3 + local == sel, animTick, ink, bg, Modifier.weight(1f))
                        }
                        repeat((3 - slice.drop(3).size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                val start = (sel - 1).coerceIn(0, (items.size - 3).coerceAtLeast(0))
                val visible = items.subList(start, minOf(start + 3, items.size))
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                        visible.forEachIndexed { localIdx, item ->
                            val isSel = start + localIdx == sel
                            val frame = if (isSel) (animTick % 4) + 1 else 1
                            val iconPath = "flipper/icons/menu/${item.iconFolder}/frame_0$frame.png"
                            val resolved = if (runCatching { context.assets.open(iconPath).close() }.isSuccess) iconPath
                            else "flipper/icons/menu/${item.iconFolder}/frame_01.png"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(32.dp)
                                    .background(if (isSel) ink else Color.Transparent, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FlipperSpriteIcon(resolved, if (isSel) bg else ink, 22.dp)
                                Text(
                                    text = item.title,
                                    color = if (isSel) bg else ink,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSel) FontWeight.Black else FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    FlipperScrollbar(items.size, sel, ink)
                }
            }
        }

        FlipperRoute.BADUSB_LIST -> FlipperLcdScrollList("BadUSB / BadKB (${state.badUsbPayloads.size})", state.badUsbPayloads.map { "${it.title} [${it.targetOs}]" }, os.listIndex, ink, bg)

        FlipperRoute.BADUSB_RUN -> {
            val payload = state.selectedPayload
            val run = state.badKbRun
            val isRunning = run.phase == DuckyRunPhase.RUNNING || run.phase == DuckyRunPhase.DELAY
            val isErr = run.phase == DuckyRunPhase.ERROR
            val facePath = when {
                isErr -> "flipper/icons/badusb/Error_18x18.png"
                isRunning -> if (animTick % 2 == 0) "flipper/icons/badusb/EviSmile1_18x21.png" else "flipper/icons/badusb/EviSmile2_18x21.png"
                run.phase == DuckyRunPhase.DONE -> "flipper/icons/badusb/EviSmile1_18x21.png"
                !state.badKbConn.isConnected -> "flipper/icons/badusb/Clock_18x18.png"
                else -> "flipper/icons/badusb/Smile_18x18.png"
            }
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(payload?.title ?: "Payload", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1)
                    Text("(${state.selectedLayout}) ${if (state.badKbConn.isConnected) "PC: ${state.badKbConn.connectedHostName?.take(12)}" else "Non connecté"}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    FlipperSpriteIcon(facePath, ink, 26.dp)
                    FlipperSpriteIcon("flipper/icons/badusb/Bad_BLE_48x22.png", ink, 40.dp)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(if (isErr) "ERR" else if (!state.badKbConn.isConnected) "BT?" else "${run.progressPercent}%", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        Text(if (isErr) run.errorText.take(18) else "${run.currentLine}/${run.totalLines}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LcdPillButton("◀ ${state.selectedLayout}", ink, bg)
                    LcdPillButton(if (isRunning) "● STOP" else if (state.badKbConn.isConnected) "● RUN" else "● CONNECT", ink, bg, true)
                    LcdPillButton("▶ PC BT", ink, bg)
                }
            }
        }

        FlipperRoute.BADUSB_BT_HOSTS -> FlipperLcdScrollList("PC Bluetooth", listOf("+ Associer un PC") + state.badKbConn.pairedHosts.map { it.name }, os.listIndex, ink, bg)

        FlipperRoute.HID_REMOTE -> {
            val modeName = when (os.hidSubMode) {
                0 -> "Média"
                1 -> "Keynote / Slides"
                2 -> "TikTok / Shorts"
                else -> "Mouse Jiggler"
            }
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("HID Remote : $modeName", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text(
                    text = when (os.hidSubMode) {
                        0 -> "▲ Vol+   ▼ Vol-   ● Play/Pause"
                        1 -> "▲ Précédent   ▼ Suivant   ● F5"
                        2 -> "▲ Haut   ▼ Bas   ● Tap/Like"
                        else -> if (os.jigglerActive) "ACTIF (curseur en mouvement)" else "OK pour démarrer Anti-Veille"
                    },
                    color = ink,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
                Text(
                    text = if (state.badKbConn.isConnected) "◀ ▶ Mode • Connecté" else "OK pour connecter un PC BT",
                    color = ink,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp
                )
            }
        }

        FlipperRoute.NFC_MENU -> FlipperLcdScrollList("NFC 13.56 MHz", listOf("Scanner un badge / carte", "Émuler une carte (HCE)", "Badges sauvés (${state.archiveFiles.count { it.extension == "nfc" }})"), os.listIndex, ink, bg)
        FlipperRoute.NFC_READING -> {
            val spinFrame = (animTick % 5) + 1
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                FlipperSpriteIcon("flipper/icons/common/Round_loader_8x8/frame_0$spinFrame.png", ink, 22.dp)
                Spacer(Modifier.height(6.dp))
                Text("Lecture NFC active...", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("Approche la carte au dos", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
        }
        FlipperRoute.NFC_RESULT -> {
            val scan = state.lastNfcScan
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(scan?.friendlyLabel ?: "Badge NFC", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text("UID: ${scan?.uidHex ?: "-"}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("Type: ${scan?.deviceType ?: "-"} (${scan?.pageDump?.size ?: 0} pages)", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sauvé /ext/nfc ✓", color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    LcdPillButton("● Émuler", ink, bg, true)
                }
            }
        }
        FlipperRoute.NFC_HCE -> Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Émulation NFC (HCE)", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text("Approche d'un lecteur NFC.", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                Text(hceLogs.lastOrNull()?.take(38) ?: "En attente...", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
            Text("↩ Retour", color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }
        FlipperRoute.NFC_SAVED -> {
            val f = state.archiveFiles.filter { it.extension == "nfc" }
            FlipperLcdScrollList("Badges NFC (${f.size})", if (f.isEmpty()) listOf("(aucun badge)") else f.map { it.name }, os.listIndex, ink, bg)
        }

        FlipperRoute.IR_MENU -> FlipperLcdScrollList("Infrared", state.irCategories.map { it.title } + "Fichiers .ir sauvés", os.listIndex, ink, bg)
        FlipperRoute.IR_REMOTE -> {
            val cat = state.irCategories.getOrNull(os.selectedIrCategoryIndex)
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(cat?.title ?: "Télécommande", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("▲ Vol+   |   ▼ Vol-", color = ink, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("◀ Ch-  [● POWER]  ▶ Ch+", color = ink, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
                Text(os.lastIrActionLabel.ifBlank { if (state.deviceReport?.hasIrEmitter == true) "IR intégré prêt" else "IR USB-C requis pour émettre" }, color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1)
            }
        }
        FlipperRoute.IR_SWEEP -> Text("Balayage ${state.irSweepIndex}/${state.irSweepTotal}", color = ink, fontFamily = FontFamily.Monospace)
        FlipperRoute.IR_SAVED -> {
            val f = state.archiveFiles.filter { it.extension == "ir" }
            FlipperLcdScrollList("Fichiers IR (${f.size})", if (f.isEmpty()) listOf("(aucun fichier)") else f.map { it.name }, os.listIndex, ink, bg)
        }

        FlipperRoute.SUBGHZ_MENU -> {
            val f = state.archiveFiles.filter { it.extension == "sub" }
            Column(Modifier.fillMaxSize()) {
                Text(if (state.usbDevices.isEmpty()) "Sub-GHz : CC1101 USB-C requis" else "Module USB-C prêt", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                FlipperLcdScrollList("Captures (${f.size})", if (f.isEmpty()) listOf("(aucune capture /ext/subghz)") else f.map { it.name }, os.listIndex, ink, bg, 2)
            }
        }

        FlipperRoute.RFID_MENU -> {
            val f = state.archiveFiles.filter { it.extension == "rfid" }
            FlipperLcdScrollList("125 kHz RFID", listOf("+ Créer clé (${state.rfidProtocols.size} protos)") + f.map { it.name }, os.listIndex, ink, bg)
        }
        FlipperRoute.RFID_PROTOCOLS -> {
            FlipperLcdScrollList("Créer Clé RFID", state.rfidProtocols.map { "${it.first} (${it.third}B)" }, os.listIndex, ink, bg)
        }

        FlipperRoute.JS_LIST -> FlipperLcdScrollList("Scripts JS (mJS)", if (state.jsScripts.isEmpty()) listOf("(aucun script)") else state.jsScripts.map { it.title }, os.listIndex, ink, bg)
        FlipperRoute.JS_RUN -> Column(Modifier.fillMaxSize()) {
            Text(state.selectedJsScript?.title ?: "mJS Output", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
            state.jsOutput.lines().take(5).forEach { line ->
                Text(line, color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        FlipperRoute.BLE_RADAR -> Column(Modifier.fillMaxSize()) {
            Text(if (state.bleScanning) "Radar BT actif (OK=Stop)" else "Radar BT (OK=Scan)", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
            FlipperLcdScrollList("", if (state.bleDevices.isEmpty()) listOf("OK pour scanner...") else state.bleDevices.map { "${it.name.take(15)} ${it.rssi}dBm" }, os.listIndex, ink, bg, 3)
        }

        FlipperRoute.KALI_MENU -> FlipperLcdScrollList("Réseau & Kali", listOf("Mon IP & Wi-Fi", "Scan ports locaux", "Test HTTPS", "Terminal Linux Android", "Console complète"), os.listIndex, ink, bg)
        FlipperRoute.KALI_RESULT -> Column(Modifier.fillMaxSize()) {
            Text(os.kaliScreenTitle, color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
            os.kaliScreenLines.take(5).forEach { Text(it, color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }

        FlipperRoute.GPIO_UART -> {
            val items = if (state.usbDevices.isEmpty()) listOf("Aucun module USB-C", "OK pour actualiser")
            else state.usbDevices.map { "${it.productName.take(16)} (${state.selectedBaudRate}b)" }
            FlipperLcdScrollList("GPIO / UART OTG", items, os.listIndex, ink, bg)
        }

        FlipperRoute.FIRMWARES -> {
            val items = listOf("+ Installer .tgz / .zip") +
                state.installedFirmwares.map { fw -> "${if (fw.id == state.activeFirmware.id) "● " else ""}${fw.name} (${fw.version})" }
            FlipperLcdScrollList("Firmwares (${state.installedFirmwares.size})", items, os.listIndex, ink, bg)
        }

        FlipperRoute.UPDATING -> {
            val p = state.installProgress
            Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(if (p.error.isNotBlank()) "Erreur Update" else "Updating...", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                if (p.error.isNotBlank()) {
                    Text(p.error.take(40), color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                } else {
                    Box(modifier = Modifier.fillMaxWidth(0.85f).height(12.dp).border(1.5.dp, ink, RoundedCornerShape(3.dp)).padding(2.dp)) {
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth((p.percent / 100f).coerceIn(0.05f, 1f)).background(ink))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${p.stage} ${p.percent}%", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }

        FlipperRoute.SNAKE -> {
            val sn = state.snakeState
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("SNAKE", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.sp)
                    Text("Score ${sn.score}  Best ${sn.highScore}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth().border(1.dp, ink)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cw = size.width / sn.width
                        val ch = size.height / sn.height
                        sn.snake.forEach { pt ->
                            drawRect(ink, Offset(pt.x * cw, pt.y * ch), Size(cw - 1f, ch - 1f))
                        }
                        drawOval(ink, Offset(sn.food.x * cw, sn.food.y * ch), Size(cw, ch))
                    }
                    if (sn.gameOver) {
                        Box(modifier = Modifier.align(Alignment.Center).background(bg).border(1.5.dp, ink).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("GAME OVER — OK", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        FlipperRoute.ARCHIVE_LIST -> {
            val f = state.archiveFiles
            FlipperLcdScrollList("Archive /ext (${f.size})", if (f.isEmpty()) listOf("(carte SD virtuelle vide)") else f.map { "[${it.category}] ${it.name}" }, os.listIndex, ink, bg)
        }
        FlipperRoute.FILE_PREVIEW -> Column(Modifier.fillMaxSize()) {
            Text(os.previewTitle, color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
            os.previewLines.take(5).forEach { Text(it, color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        FlipperRoute.SETTINGS -> FlipperLcdScrollList(
            "Settings",
            listOf(
                "Clavier: ${state.selectedLayout}",
                "Menu: ${os.menuStyle.label}",
                "Coque: ${os.shellStyle.label}",
                "Écran: ${os.lcdTheme.label}",
                "Son: ${if (os.soundEnabled) "ON" else "OFF"}",
                "Vibration: ${if (os.hapticsEnabled) "ON" else "OFF"}",
                "À propos",
                "Mode Simple"
            ),
            os.listIndex,
            ink,
            bg
        )
        FlipperRoute.ABOUT -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            Text("DEAPH-Flipper v2.0.0", color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text("FW: ${state.activeFirmware.name}", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("RFID: ${state.rfidProtocols.size} protos • mJS: OK", color = ink, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            Text("Assets: flipperzero-fw (GPLv3)", color = ink, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
        }
    }
}

@Composable
private fun GridMenuCell(
    title: String,
    iconFolder: String,
    selected: Boolean,
    animTick: Int,
    ink: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val frame = if (selected) (animTick % 4) + 1 else 1
    val candidate = "flipper/icons/menu/$iconFolder/frame_0$frame.png"
    val path = if (runCatching { context.assets.open(candidate).close() }.isSuccess) candidate else "flipper/icons/menu/$iconFolder/frame_01.png"

    Column(
        modifier = modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) ink else Color.Transparent)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        FlipperSpriteIcon(path, if (selected) bg else ink, 20.dp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = title.substringBefore(" "),
            color = if (selected) bg else ink,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FlipperLcdScrollList(title: String, items: List<String>, selectedIndex: Int, ink: Color, bg: Color, maxVisible: Int = 3) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (title.isNotBlank()) {
            Text(title, color = ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 11.sp, maxLines = 1)
            Spacer(Modifier.height(2.dp))
        }
        if (items.isEmpty()) return
        val sel = selectedIndex.coerceIn(0, items.lastIndex)
        val start = (sel - 1).coerceIn(0, (items.size - maxVisible).coerceAtLeast(0))
        val slice = items.subList(start, minOf(start + maxVisible, items.size))

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly) {
                slice.forEachIndexed { i, text ->
                    val isSel = start + i == sel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSel) ink else Color.Transparent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(text, color = if (isSel) bg else ink, fontFamily = FontFamily.Monospace, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (items.size > maxVisible) FlipperScrollbar(items.size, sel, ink)
        }
    }
}

@Composable
private fun FlipperScrollbar(total: Int, current: Int, ink: Color) {
    if (total <= 1) return
    Column(
        modifier = Modifier.width(6.dp).fillMaxHeight().padding(start = 3.dp, top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val pos = current.coerceIn(0, total - 1)
        val slots = total.coerceAtMost(8)
        for (i in 0 until slots) {
            val active = (pos * slots) / total == i
            Box(
                modifier = Modifier
                    .width(if (active) 4.dp else 2.dp)
                    .weight(1f)
                    .padding(vertical = 1.dp)
                    .background(if (active) ink else ink.copy(alpha = 0.25f), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun LcdPillButton(text: String, ink: Color, bg: Color, inverted: Boolean = false) {
    Box(
        modifier = Modifier
            .background(if (inverted) ink else Color.Transparent, RoundedCornerShape(4.dp))
            .border(1.dp, ink, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = if (inverted) bg else ink, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.sp)
    }
}

@Composable
private fun FlipperSpriteIcon(path: String, tint: Color, size: Dp) {
    val context = LocalContext.current
    val bmp = remember(path) { FlipperSpriteLoader.loadMonochromeSprite(context, path) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = Modifier.size(size),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
            colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
        )
    }
}

@Composable
private fun FlipperDPad(
    size: Dp,
    shell: ShellPalette,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(10.dp, CircleShape)
            .background(Brush.radialGradient(listOf(shell.buttonBg, shell.border)), CircleShape)
            .border(3.dp, shell.border, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val dirSize = (size * 0.25f).coerceAtLeast(44.dp)
        DPadDirectionButton(Icons.Default.KeyboardArrowUp, "Haut", shell.buttonIcon, dirSize, Modifier.align(Alignment.TopCenter).padding(top = 6.dp), onUp)
        DPadDirectionButton(Icons.Default.KeyboardArrowDown, "Bas", shell.buttonIcon, dirSize, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), onDown)
        DPadDirectionButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Gauche", shell.buttonIcon, dirSize, Modifier.align(Alignment.CenterStart).padding(start = 6.dp), onLeft)
        DPadDirectionButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Droite", shell.buttonIcon, dirSize, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp), onRight)

        PhysicalRoundButton(size * 0.38f, FlipperOrangeAccent, Color(0xFFCC6000), onOk) {
            Text("OK", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
    }
}

@Composable
private fun DPadDirectionButton(
    icon: ImageVector,
    desc: String,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, label = "dpadScale")

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(if (pressed) Color(0x30FF7A00) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(size * 0.65f))
    }
}

@Composable
private fun PhysicalRoundButton(
    size: Dp,
    containerColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.91f else 1f, label = "roundScale")

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .shadow(if (pressed) 2.dp else 8.dp, CircleShape)
            .clip(CircleShape)
            .background(containerColor)
            .border(2.5.dp, borderColor, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
