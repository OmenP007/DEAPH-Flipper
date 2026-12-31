package com.deaph.flipper.ui

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deaph.flipper.badusb.DuckyRunPhase
import com.deaph.flipper.firmware.FirmwareMenuStyle
import com.deaph.flipper.hal.FlipperHceService
import com.deaph.flipper.hal.NdefWriteRequest
import com.deaph.flipper.hal.NdefWriteType
import com.deaph.flipper.hal.UsbOtgBridge
import com.deaph.flipper.storage.BadUsbPayload
import com.deaph.flipper.storage.FlipperStoredFile
import com.deaph.flipper.storage.IrFileBuilder
import com.deaph.flipper.storage.JsFlipperScript
import com.deaph.flipper.storage.SubGhzInfo
import com.deaph.flipper.ui.theme.CyberCyan
import com.deaph.flipper.ui.theme.CyberMuted
import com.deaph.flipper.ui.theme.CyberSurface
import com.deaph.flipper.ui.theme.CyberSurfaceAlt
import com.deaph.flipper.ui.theme.CyberWarn
import com.deaph.flipper.ui.theme.FlipperOrange
import com.deaph.flipper.ui.theme.KaliGreen
import com.deaph.flipper.viewmodel.AppDisplayMode
import com.deaph.flipper.viewmodel.DeaphUiState
import com.deaph.flipper.viewmodel.FlipperShellStyle
import com.deaph.flipper.viewmodel.FlipperViewModel
import com.deaph.flipper.viewmodel.PayloadSection
import com.deaph.flipper.viewmodel.SimpleTab
import kotlin.math.roundToInt

@Composable
fun SimpleModeContent(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onRequestBlePermissions: () -> Unit,
    onMakeBtDiscoverable: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onPickFirmwareFile: () -> Unit
) {
    when (state.simpleTab) {
        SimpleTab.HOME -> SimpleHomeTab(state, viewModel, onPickFirmwareFile)
        SimpleTab.PAYLOADS -> SimplePayloadsTab(state, viewModel, onRequestBlePermissions, onMakeBtDiscoverable, onOpenBluetoothSettings)
        SimpleTab.KALI -> SimpleToolsTab(state, viewModel, onRequestBlePermissions)
        SimpleTab.ARCHIVE -> SimpleArchiveTab(state, viewModel, onPickFirmwareFile)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimpleHomeTab(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onPickFirmwareFile: () -> Unit
) {
    val report = state.deviceReport
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A140B)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("DEAPH-Flipper Physique", color = FlipperOrange, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "Pivote le téléphone en paysage pour afficher le boîtier horizontal 1:1 en plein écran.",
                        color = Color(0xFFE5ECF4),
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.setDisplayMode(AppDisplayMode.FLIPPER) },
                            colors = ButtonDefaults.buttonColors(containerColor = FlipperOrange),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Gamepad, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Flipper", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = onPickFirmwareFile,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Installer FW", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item {
            SectionCard("Firmware actif & Apparence") {
                Text(
                    "${state.activeFirmware.name} (${state.activeFirmware.version})",
                    color = KaliGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    "Niveau Dauphin ${state.dolphin.level} • XP ${state.dolphin.xp}/${state.dolphin.nextLevelXp} • ${state.rfidProtocols.size} protocoles RFID • mJS actif",
                    color = CyberMuted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FirmwareMenuStyle.entries.forEach { st ->
                        FilterChip(
                            selected = state.flipperOs.menuStyle == st,
                            onClick = { viewModel.setMenuStyle(st) },
                            label = { Text(st.label, fontSize = 11.sp) }
                        )
                    }
                    FlipperShellStyle.entries.forEach { sh ->
                        FilterChip(
                            selected = state.flipperOs.shellStyle == sh,
                            onClick = { viewModel.setShellStyle(sh) },
                            label = { Text("Coque ${sh.label}", fontSize = 11.sp) }
                        )
                    }
                }
                if (state.installedFirmwares.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text("Firmwares installés :", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                        state.installedFirmwares.forEach { fw ->
                            FilterChip(
                                selected = fw.id == state.activeFirmware.id,
                                onClick = { viewModel.activateFirmware(fw) },
                                label = { Text(fw.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard("Capacités de cet appareil") {
                if (report != null) {
                    Text(
                        "${report.manufacturer} ${report.model} • Android ${report.androidVersion} • Batterie ${report.batteryPercent}%",
                        color = CyberCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    report.capabilities.forEach { cap ->
                        val badgeColor = when {
                            cap.supported && cap.enabled -> KaliGreen
                            cap.supported -> CyberWarn
                            else -> CyberMuted
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .background(CyberSurfaceAlt, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cap.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(cap.statusBadge, color = badgeColor, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Text(cap.detail, color = Color(0xFFB7C4D6), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimplePayloadsTab(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onRequestBlePermissions: () -> Unit,
    onMakeBtDiscoverable: () -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    var editingPayload by remember { mutableStateOf<BadUsbPayload?>(null) }
    var creatingBadUsb by remember { mutableStateOf(false) }
    var creatingJs by remember { mutableStateOf(false) }
    var editingJs by remember { mutableStateOf<JsFlipperScript?>(null) }
    var rfidHex by remember { mutableStateOf("2A 00 4F 11 9B") }
    var selectedRfidProto by remember { mutableStateOf("EM4100") }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PayloadSection.entries.forEach { sec ->
                FilterChip(
                    selected = state.payloadSection == sec,
                    onClick = { viewModel.selectPayloadSection(sec) },
                    label = { Text(sec.label) }
                )
            }
        }

        when (state.payloadSection) {
            PayloadSection.BADKB -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionCard("Clavier sans fil BadKB (Bluetooth HID)") {
                        val conn = state.badKbConn
                        Text(conn.statusText, color = if (conn.isConnected) KaliGreen else CyberWarn, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onRequestBlePermissions(); onMakeBtDiscoverable() }) { Text("Associer un PC") }
                            OutlinedButton(onClick = onOpenBluetoothSettings) { Text("Réglages BT") }
                            if (conn.isConnected) OutlinedButton(onClick = { viewModel.disconnectBadKbHost() }) { Text("Déconnecter") }
                        }
                        if (conn.pairedHosts.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                conn.pairedHosts.forEach { host ->
                                    val isCur = host.address == conn.connectedHostAddress
                                    FilterChip(
                                        selected = isCur,
                                        onClick = { onRequestBlePermissions(); viewModel.connectBadKbHost(host.address) },
                                        label = { Text(if (isCur) "${host.name} ✓" else host.name, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                            listOf("fr-FR", "en-US", "fr-BE", "fr-CH", "fr-CA", "de-DE").forEach { l ->
                                FilterChip(
                                    selected = state.selectedLayout == l,
                                    onClick = { viewModel.selectKeyboardLayout(l) },
                                    label = { Text(if (l == "fr-FR") "FR (AZERTY)" else l, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                val run = state.badKbRun
                if (run.phase != DuckyRunPhase.IDLE) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = CyberSurfaceAlt), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${run.scriptName} (${run.phase.name})", color = if (run.phase == DuckyRunPhase.ERROR) CyberWarn else KaliGreen, fontWeight = FontWeight.Bold)
                                    Text("${run.progressPercent}%", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(progress = { run.progressPercent / 100f }, modifier = Modifier.fillMaxWidth(), color = FlipperOrange)
                                if (run.errorText.isNotBlank()) Text(run.errorText, color = CyberWarn, fontSize = 12.sp)
                                if (run.phase in listOf(DuckyRunPhase.RUNNING, DuckyRunPhase.DELAY, DuckyRunPhase.PAUSED)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { viewModel.togglePauseBadKb() }) { Text(if (run.phase == DuckyRunPhase.PAUSED) "Reprendre" else "Pause") }
                                        Button(onClick = { viewModel.stopBadKb() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))) {
                                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("Stop")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Payloads (${state.badUsbPayloads.size})", color = Color.White, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { creatingBadUsb = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nouveau")
                        }
                    }
                }

                items(state.badUsbPayloads, key = { it.id }) { p ->
                    Card(colors = CardDefaults.cardColors(containerColor = CyberSurface), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.title, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(p.targetOs, color = FlipperOrange, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(p.description, color = CyberMuted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onRequestBlePermissions(); viewModel.startOrStopBadKb(p) }, colors = ButtonDefaults.buttonColors(containerColor = FlipperOrange)) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                    Text("Lancer", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = { editingPayload = p }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Éditer")
                                }
                            }
                        }
                    }
                }
            }

            PayloadSection.REMOTE -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    SectionCard("Télécommande HID & Pavé tactile Bluetooth") {
                        Text(state.badKbConn.statusText, color = if (state.badKbConn.isConnected) KaliGreen else CyberWarn, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        // Touchpad mouse surface
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .background(CyberSurfaceAlt, RoundedCornerShape(12.dp))
                                .border(1.5.dp, FlipperOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        viewModel.sendHidMouseMove((drag.x * 1.4f).roundToInt(), (drag.y * 1.4f).roundToInt())
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Glisse ton doigt ici (Souris PC)", color = CyberMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.sendHidMouseClick(1) }, modifier = Modifier.weight(1f)) { Text("Clic Gauche") }
                            OutlinedButton(onClick = { viewModel.sendHidMouseClick(2) }, modifier = Modifier.weight(1f)) { Text("Clic Droit") }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { viewModel.sendHidConsumer(0x00CD) }) { Text("Play / Pause") }
                            FilledTonalButton(onClick = { viewModel.sendHidConsumer(0x00E9) }) { Text("Vol +") }
                            FilledTonalButton(onClick = { viewModel.sendHidConsumer(0x00EA) }) { Text("Vol -") }
                            FilledTonalButton(onClick = { viewModel.sendHidConsumer(0x00E2) }) { Text("Muet") }
                            FilledTonalButton(onClick = { viewModel.sendHidKey(0, 0x4F) }) { Text("Slide →") }
                            FilledTonalButton(onClick = { viewModel.sendHidKey(0, 0x50) }) { Text("← Slide") }
                            FilledTonalButton(onClick = { viewModel.toggleMouseJiggler() }) {
                                Text(if (state.flipperOs.jigglerActive) "Stop Jiggler" else "Mouse Jiggler")
                            }
                        }
                    }
                }
            }

            PayloadSection.IR -> {
                val activeCat = state.irCategories.firstOrNull { it.id == state.selectedIrCategoryId } ?: state.irCategories.firstOrNull()
                var irFileName by remember { mutableStateOf("custom_remote.ir") }
                var irSigName by remember { mutableStateOf("Power") }
                var irProto by remember { mutableStateOf("NEC") }
                var irAddr by remember { mutableStateOf("04 00 00 00") }
                var irCmd by remember { mutableStateOf("08 00 00 00") }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = CyberSurfaceAlt), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Télécommandes Universelles", color = FlipperOrange, fontWeight = FontWeight.Bold)
                                Text(
                                    if (state.deviceReport?.hasIrEmitter == true) "Émetteur infrarouge intégré prêt."
                                    else "Cet appareil n'a pas de LED infrarouge : branche un module IR USB-C pour émettre.",
                                    color = Color(0xFFD5DFEC),
                                    fontSize = 12.sp
                                )
                                if (state.lastIrFeedback.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(state.lastIrFeedback, color = KaliGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.irCategories.forEach { cat ->
                                FilterChip(selected = cat.id == activeCat?.id, onClick = { viewModel.selectIrCategory(cat.id) }, label = { Text(cat.title) })
                            }
                        }
                    }
                    if (activeCat != null) {
                        item {
                            val powerBtn = activeCat.buttons.firstOrNull { it.signalName.equals("Power", true) } ?: activeCat.buttons.firstOrNull()
                            if (powerBtn != null) {
                                Button(
                                    onClick = { viewModel.startOrStopIrSweep(powerBtn) },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (state.irSweepActive) Color(0xFFDC2626) else FlipperOrange)
                                ) {
                                    Text(
                                        if (state.irSweepActive) "Arrêter Balayage (${state.irSweepIndex}/${state.irSweepTotal})"
                                        else "Balayage Universel Power (${powerBtn.variants.size} codes)",
                                        color = if (state.irSweepActive) Color.White else Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            SectionCard("${activeCat.title} (${activeCat.subtitle})") {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    activeCat.buttons.take(24).forEach { btn ->
                                        FilledTonalButton(onClick = { viewModel.triggerIrButton(btn) }) {
                                            Icon(Icons.Default.SettingsRemote, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("${btn.label} (${btn.variants.size})", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SectionCard("Créateur de fichier .ir (FlipperFormat)") {
                            Text("Crée de vrais signaux infrarouges enregistrés dans /ext/infrared/.", color = CyberMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                IrFileBuilder.SUPPORTED_PROTOCOLS.forEach { p ->
                                    FilterChip(selected = irProto == p, onClick = { irProto = p }, label = { Text(p, fontSize = 11.sp) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = irFileName, onValueChange = { irFileName = it }, label = { Text("Fichier") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = irSigName, onValueChange = { irSigName = it }, label = { Text("Signal") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = irAddr, onValueChange = { irAddr = it }, label = { Text("Adresse Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = irCmd, onValueChange = { irCmd = it }, label = { Text("Commande Hex") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { viewModel.createIrSignalFile(irFileName, irSigName, irProto, irAddr, irCmd) }) {
                                Text("Enregistrer .ir")
                            }
                            if (state.irBuilderResult.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.irBuilderResult, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            PayloadSection.NFC -> {
                val activity = LocalContext.current as? Activity
                val hceLogs by FlipperHceService.logs.collectAsStateWithLifecycle()
                var writeType by remember { mutableStateOf(NdefWriteType.URI) }
                var writePrimary by remember { mutableStateOf("https://github.com/OmenP007/DEAPH-Flipper") }
                var writeSecondary by remember { mutableStateOf("") }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        SectionCard("Scanner un badge / carte NFC") {
                            Button(
                                onClick = { if (activity != null) viewModel.toggleNfcReader(activity, !state.nfcReaderActive) },
                                colors = ButtonDefaults.buttonColors(containerColor = if (state.nfcReaderActive) KaliGreen else FlipperOrange)
                            ) {
                                Icon(Icons.Default.Nfc, contentDescription = null, tint = Color.Black)
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.nfcReaderActive) "Lecture active — Passe une carte" else "Scanner NFC", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            state.lastNfcScan?.let { scan ->
                                Spacer(Modifier.height(10.dp))
                                Column(Modifier.fillMaxWidth().background(CyberSurfaceAlt, RoundedCornerShape(10.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(scan.friendlyLabel, color = KaliGreen, fontWeight = FontWeight.Bold)
                                    Text("UID : ${scan.uidHex}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                    Text("Type : ${scan.deviceType}", color = CyberCyan, fontSize = 12.sp)
                                    if (scan.detectedAids.isNotEmpty()) Text("EMV : ${scan.detectedAids.joinToString()}", color = FlipperOrange, fontSize = 12.sp)
                                    if (scan.ndefSummary.isNotBlank()) Text("NDEF : ${scan.ndefSummary}", color = Color.White, fontSize = 12.sp)
                                    if (scan.pageDump.isNotEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("Pages NTAG / Ultralight (${scan.pageDump.size}) :", color = CyberCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        scan.pageDump.take(12).forEach { Text(it, color = Color(0xFFB7C4D6), fontFamily = FontFamily.Monospace, fontSize = 10.sp) }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SectionCard("Écrivain NFC NDEF (URL / Texte / Wi-Fi)") {
                            Text("Écrit un vrai enregistrement NDEF sur un tag NTAG / Ultralight vierge ou réinscriptible.", color = CyberMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                NdefWriteType.entries.forEach { t ->
                                    FilterChip(selected = writeType == t, onClick = { writeType = t }, label = { Text(t.label, fontSize = 11.sp) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = writePrimary,
                                onValueChange = { writePrimary = it },
                                label = {
                                    Text(
                                        when (writeType) {
                                            NdefWriteType.URI -> "URL (https://...)"
                                            NdefWriteType.TEXT -> "Texte"
                                            NdefWriteType.WIFI -> "Nom Wi-Fi (SSID)"
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (writeType == NdefWriteType.WIFI) {
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = writeSecondary,
                                    onValueChange = { writeSecondary = it },
                                    label = { Text("Mot de passe WPA2 (optionnel)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (activity != null) {
                                        if (state.nfcWriteArmed) viewModel.cancelNfcWrite(activity)
                                        else viewModel.armNfcWrite(activity, NdefWriteRequest(writeType, writePrimary, writeSecondary))
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = if (state.nfcWriteArmed) Color(0xFFDC2626) else FlipperOrange)
                            ) {
                                Text(
                                    if (state.nfcWriteArmed) "Annuler écriture" else "Écrire sur tag NFC",
                                    color = if (state.nfcWriteArmed) Color.White else Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (state.nfcWriteStatus.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.nfcWriteStatus, color = CyberCyan, fontSize = 12.sp)
                            }
                        }
                    }
                    item {
                        SectionCard("Émulation NFC (HCE)") {
                            Text("L'appareil répond automatiquement aux lecteurs NFC compatibles lorsque l'écran est actif.", color = CyberMuted, fontSize = 12.sp)
                            hceLogs.takeLast(4).forEach { Text(it, color = CyberCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
                        }
                    }
                }
            }

            PayloadSection.JS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Moteur JavaScript Flipper (mJS)", color = Color.White, fontWeight = FontWeight.Bold)
                        FilledTonalButton(onClick = { creatingJs = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Script JS")
                        }
                    }
                }
                if (state.jsOutput.isNotBlank()) {
                    item {
                        Text(
                            state.jsOutput,
                            color = KaliGreen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth().background(Color(0xFF040608), RoundedCornerShape(10.dp)).padding(10.dp)
                        )
                    }
                }
                items(state.jsScripts, key = { it.id }) { sc ->
                    Card(colors = CardDefaults.cardColors(containerColor = CyberSurface)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(sc.title, color = FlipperOrange, fontWeight = FontWeight.Bold)
                            Text(sc.code.lineSequence().take(3).joinToString("\n"), color = CyberMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.runJsScript(sc) }) { Text("Exécuter (mJS)") }
                                OutlinedButton(onClick = { editingJs = sc }) { Text("Voir / Éditer") }
                            }
                        }
                    }
                }
            }

            PayloadSection.RF -> {
                var subInput by remember { mutableStateOf("Filetype: Flipper SubGhz RAW File\nVersion: 1\nFrequency: 433920000\nPreset: FuriHalSubGhzPresetOok650Async\nProtocol: RAW\nRAW_Data: 500 -500 1000 -250 750 -500 500 -1000") }
                var subKeyHex by remember { mutableStateOf("00 00 00 00 00 54 12 AB") }
                val subFiles = state.archiveFiles.filter { it.extension.equals("sub", true) }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        SectionCard("RFID 125 kHz (.rfid — ${state.rfidProtocols.size} protocoles C)") {
                            Text("Génère ET décode de vraies clés Flipper via lib/lfrfid (Facility Code / Card ID / Parité).", color = CyberMuted, fontSize = 12.sp)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                state.rfidProtocols.take(16).forEach { (proto, _, _) ->
                                    FilterChip(selected = selectedRfidProto == proto, onClick = { selectedRfidProto = proto }, label = { Text(proto, fontSize = 11.sp) })
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = rfidHex, onValueChange = { rfidHex = it }, label = { Text("Données Hex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.createRfidKey(selectedRfidProto, rfidHex) }, modifier = Modifier.weight(1f)) {
                                    Text("Créer .rfid", maxLines = 1)
                                }
                                OutlinedButton(onClick = { viewModel.decodeRfidKey(selectedRfidProto, rfidHex) }, modifier = Modifier.weight(1f)) {
                                    Text("Décoder (C)", maxLines = 1)
                                }
                            }
                            if (state.rfidDecodeResult.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.rfidDecodeResult, color = CyberCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                            if (state.rfidBuildResult.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.rfidBuildResult, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                        }
                    }
                    item {
                        SectionCard("Analyseur Sub-GHz (.sub & Forme d'onde RAW)") {
                            Text("Analyse les fichiers .sub et visualise les impulsions RAW_Data. La radio 300–928 MHz physique exige un module CC1101 externe.", color = CyberMuted, fontSize = 12.sp)
                            if (subFiles.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    subFiles.take(8).forEach { sf ->
                                        FilterChip(selected = false, onClick = { viewModel.analyzeSubGhzFile(sf) }, label = { Text(sf.name, fontSize = 11.sp) })
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = subInput,
                                onValueChange = { subInput = it },
                                label = { Text("Contenu .sub") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.analyzeSubGhzText(subInput, "Saisie") }, modifier = Modifier.weight(1f)) {
                                    Text("Analyser .sub", maxLines = 1)
                                }
                                OutlinedButton(onClick = { viewModel.createSubGhzSampleFile(433920000L, "Princeton", subKeyHex) }, modifier = Modifier.weight(1f)) {
                                    Text("Créer Princeton", maxLines = 1)
                                }
                            }
                            if (state.subGhzFeedback.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(state.subGhzFeedback, color = FlipperOrange, fontSize = 11.sp)
                            }
                            state.subGhzPreview?.let { info ->
                                Spacer(Modifier.height(8.dp))
                                Column(
                                    Modifier.fillMaxWidth().background(CyberSurfaceAlt, RoundedCornerShape(10.dp)).padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    info.summaryLines.forEach { line ->
                                        Text(line, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                    if (info.rawTimingsUs.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        SubGhzWaveformCanvas(info)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPayload?.let { p ->
        ScriptEditDialog("Éditer Payload BadKB", p.fileName, p.script, { editingPayload = null }) { n, b ->
            viewModel.saveCustomBadUsbScript(n, b); editingPayload = null
        }
    }
    if (creatingBadUsb) {
        ScriptEditDialog("Nouveau Script BadKB", "Script.txt", "REM Script BadKB\nDELAY 500\nSTRINGLN Hello!\n", { creatingBadUsb = false }) { n, b ->
            viewModel.saveCustomBadUsbScript(n, b); creatingBadUsb = false
        }
    }
    editingJs?.let { sc ->
        ScriptEditDialog("Éditer Script JS", sc.fileName, sc.code, { editingJs = null }) { n, b ->
            viewModel.saveCustomJsScript(n, b); editingJs = null
        }
    }
    if (creatingJs) {
        ScriptEditDialog("Nouveau Script JS", "mon_script.js", "print(\"DEAPH-Flipper mJS OK\");\nlet math = require(\"math\");\nprint(math.sqrt(144));\n", { creatingJs = false }) { n, b ->
            viewModel.saveCustomJsScript(n, b); creatingJs = false
        }
    }
}

@Composable
private fun ScriptEditDialog(title: String, initialName: String, initialBody: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var body by remember { mutableStateOf(initialBody) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du fichier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().height(220.dp), textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp))
            }
        },
        confirmButton = { Button(onClick = { onSave(name, body) }) { Text("Sauvegarder") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimpleToolsTab(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onRequestBlePermissions: () -> Unit
) {
    var cmdInput by remember { mutableStateOf("") }
    var uartCmd by remember { mutableStateOf("device_info") }
    var linuxMsg by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionCard("Radar Bluetooth LE") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { onRequestBlePermissions(); viewModel.toggleBleScan(!state.bleScanning) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (state.bleScanning) KaliGreen else FlipperOrange)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.bleScanning) "Stop" else "Scanner", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    Text(state.bleStatus, color = CyberCyan, fontSize = 12.sp)
                }
                state.gattDetails.forEach { Text(it, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
            }
        }
        items(state.bleDevices.take(10)) { dev ->
            Card(colors = CardDefaults.cardColors(containerColor = CyberSurface)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dev.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${dev.address} • ${dev.rssi} dBm", color = CyberMuted, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { viewModel.inspectBleGatt(dev.address) }) { Text("GATT", fontSize = 11.sp) }
                }
            }
        }

        item {
            SectionCard("Moniteur Série GPIO / UART (USB-C OTG)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    UsbOtgBridge.SUPPORTED_BAUD_RATES.forEach { b ->
                        FilterChip(selected = state.selectedBaudRate == b, onClick = { viewModel.selectBaudRate(b) }, label = { Text("$b", fontSize = 11.sp) })
                    }
                }
                if (state.usbDevices.isEmpty()) {
                    Text("Branche un Flipper Zero, ESP32 ou adaptateur série en USB-C.", color = CyberMuted, fontSize = 12.sp)
                } else {
                    state.usbDevices.forEach { dev ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(dev.productName, color = FlipperOrange, fontWeight = FontWeight.Bold)
                            if (!dev.hasPermission) Button(onClick = { viewModel.requestUsbPermission(dev.deviceName) }) { Text("Autoriser") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = uartCmd, onValueChange = { uartCmd = it }, modifier = Modifier.weight(1f), singleLine = true)
                        Button(onClick = { state.usbDevices.firstOrNull()?.let { viewModel.sendUartCommand(it.deviceName, uartCmd) } }) { Text("Envoyer") }
                    }
                }
                if (state.uartLog.isNotBlank()) {
                    Text(state.uartLog, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }

        item {
            SectionCard("Outils Réseau & Kali") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { viewModel.runQuickKaliTool("net") }) { Text("IP & Wi-Fi") }
                    FilledTonalButton(onClick = { viewModel.runQuickKaliTool("scan") }) { Text("Scan local") }
                    FilledTonalButton(onClick = { viewModel.runQuickKaliTool("http") }) { Text("Test HTTPS") }
                    OutlinedButton(onClick = { linuxMsg = viewModel.openLinuxTerminal() }) { Text("Terminal Linux") }
                }
                if (linuxMsg.isNotBlank()) Text(linuxMsg, color = CyberWarn, fontSize = 12.sp)
                if (state.kaliQuickResult.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.kaliQuickResult, color = KaliGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF040608), RoundedCornerShape(8.dp)).padding(8.dp).verticalScroll(rememberScrollState())) {
                    state.terminalOutput.forEach { line ->
                        Text(line, color = if (line.startsWith("kali@flipper")) FlipperOrange else Color(0xFFD0FFE0), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = cmdInput, onValueChange = { cmdInput = it }, modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("Ex: js print(2+2); ou help") })
                    Button(enabled = !state.terminalBusy, onClick = { viewModel.runKaliCommand(cmdInput); cmdInput = "" }) { Text(if (state.terminalBusy) "..." else "Run") }
                }
            }
        }
    }
}

@Composable
private fun SimpleArchiveTab(
    state: DeaphUiState,
    viewModel: FlipperViewModel,
    onPickFirmwareFile: () -> Unit
) {
    var filterCat by remember { mutableStateOf("Tous") }
    var viewingFile by remember { mutableStateOf<FlipperStoredFile?>(null) }
    var fileDraft by remember { mutableStateOf("") }

    val cats = listOf("Tous", "BadUSB", "NFC", "Infrarouge", "Sub-GHz", "RFID 125kHz", "Scripts JS", "Firmwares")
    val filtered = if (filterCat == "Tous") state.archiveFiles else state.archiveFiles.filter { it.category == filterCat }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Carte SD /ext/",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = onPickFirmwareFile) {
                Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Importer FW", maxLines = 1, fontSize = 12.sp)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.forEach { cat -> FilterChip(selected = filterCat == cat, onClick = { filterCat = cat }, label = { Text(cat, fontSize = 11.sp) }) }
        }
        if (filtered.isEmpty()) {
            Text("Aucun fichier dans cette catégorie. Scanne un badge NFC, crée un script ou importe un firmware .tgz / .zip.", color = CyberMuted, fontSize = 12.sp)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered, key = { it.absolutePath }) { f ->
                Card(colors = CardDefaults.cardColors(containerColor = CyberSurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, fontWeight = FontWeight.Bold, color = FlipperOrange)
                                Text("${f.folder} • ${f.sizeBytes} o", color = CyberMuted, fontSize = 11.sp)
                            }
                            IconButton(onClick = { viewModel.deleteArchivedFile(f) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = CyberMuted)
                            }
                        }
                        Text(f.preview, color = Color(0xFFAEBBD0), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        if (f.extension !in listOf("tgz", "zip", "dfu", "ths", "bm")) {
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(onClick = {
                                viewModel.openFile(f)
                                fileDraft = viewModel.uiState.value.openedFileContent
                                viewingFile = f
                            }) { Text("Ouvrir / Modifier") }
                        }
                    }
                }
            }
        }
    }

    viewingFile?.let { f ->
        ScriptEditDialog(f.name, f.name, fileDraft, { viewingFile = null }) { n, b ->
            viewModel.saveArchiveFile(n, b); viewingFile = null
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CyberSurface), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun SubGhzWaveformCanvas(info: SubGhzInfo) {
    val timings = info.rawTimingsUs.take(120)
    val totalAbs = timings.sumOf { kotlin.math.abs(it.toLong()) }.coerceAtLeast(1L).toFloat()
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(Color(0xFF06090D), RoundedCornerShape(8.dp))
            .border(1.dp, FlipperOrange.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        val highY = size.height * 0.2f
        val lowY = size.height * 0.82f
        drawLine(Color(0x33FFFFFF), Offset(0f, size.height * 0.51f), Offset(size.width, size.height * 0.51f), strokeWidth = 1f)
        val path = Path()
        var x = 0f
        timings.forEachIndexed { idx, pulse ->
            val y = if (pulse >= 0) highY else lowY
            val segW = (kotlin.math.abs(pulse).toFloat() / totalAbs) * size.width
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            x += segW
            path.lineTo(x.coerceAtMost(size.width), y)
        }
        drawPath(path, color = FlipperOrange, style = Stroke(width = 3f))
    }
}
