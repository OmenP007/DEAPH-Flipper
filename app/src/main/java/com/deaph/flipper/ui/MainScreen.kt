package com.deaph.flipper.ui

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deaph.flipper.ui.flipper.FlipperPhysicalScreen
import com.deaph.flipper.ui.theme.CyberBlack
import com.deaph.flipper.ui.theme.CyberSurface
import com.deaph.flipper.ui.theme.FlipperOrange
import com.deaph.flipper.viewmodel.AppDisplayMode
import com.deaph.flipper.viewmodel.FlipperViewModel
import com.deaph.flipper.viewmodel.SimpleTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: FlipperViewModel,
    onRequestBlePermissions: () -> Unit,
    onMakeBtDiscoverable: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onPickFirmwareFile: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val config = LocalConfiguration.current
    val activity = LocalContext.current as? Activity
    val immersiveLandscape = state.displayMode == AppDisplayMode.FLIPPER &&
        config.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Hide Android system bars in landscape Flipper Mode for true 1:1 physical console feel
    LaunchedEffect(immersiveLandscape) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (immersiveLandscape) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Scaffold(
        containerColor = CyberBlack,
        topBar = {
            if (!immersiveLandscape) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "DEAPH-Flipper",
                                fontWeight = FontWeight.ExtraBold,
                                color = FlipperOrange,
                                fontSize = 17.sp
                            )
                            Spacer(Modifier.width(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppDisplayMode.entries.forEach { mode ->
                                    val selected = state.displayMode == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.setDisplayMode(mode) },
                                        label = {
                                            Text(
                                                text = mode.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = FlipperOrange,
                                            selectedLabelColor = Color.Black
                                        )
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CyberSurface)
                )
            }
        },
        bottomBar = {
            if (state.displayMode == AppDisplayMode.SIMPLE) {
                NavigationBar(containerColor = CyberSurface) {
                    SimpleTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = state.simpleTab == tab,
                            onClick = { viewModel.selectSimpleTab(tab) },
                            icon = { Icon(iconForSimpleTab(tab), contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = if (immersiveLandscape) 0.dp else 10.dp, vertical = if (immersiveLandscape) 0.dp else 6.dp)
        ) {
            if (state.displayMode == AppDisplayMode.FLIPPER) {
                FlipperPhysicalScreen(
                    state = state,
                    viewModel = viewModel,
                    onRequestBlePermissions = onRequestBlePermissions,
                    onMakeBtDiscoverable = onMakeBtDiscoverable,
                    onPickFirmwareFile = onPickFirmwareFile
                )
            } else {
                SimpleModeContent(
                    state = state,
                    viewModel = viewModel,
                    onRequestBlePermissions = onRequestBlePermissions,
                    onMakeBtDiscoverable = onMakeBtDiscoverable,
                    onOpenBluetoothSettings = onOpenBluetoothSettings,
                    onPickFirmwareFile = onPickFirmwareFile
                )
            }
        }
    }
}

private fun iconForSimpleTab(tab: SimpleTab): ImageVector = when (tab) {
    SimpleTab.HOME -> Icons.Default.Home
    SimpleTab.PAYLOADS -> Icons.Default.Bolt
    SimpleTab.KALI -> Icons.Default.Terminal
    SimpleTab.ARCHIVE -> Icons.Default.Folder
}
