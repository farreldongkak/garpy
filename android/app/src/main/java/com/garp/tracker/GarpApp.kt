package com.garp.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun GarpApp(store: GarpStore, sharedText: String?, onSharedConsumed: () -> Unit) {
    val colors = if (store.darkTheme) DarkGarpColors else LightGarpColors
    CompositionLocalProvider(LocalGarpColors provides colors) {
        MaterialTheme(colorScheme = garpMaterialScheme(colors)) {
            val c = LocalGarpColors.current
            Box(Modifier.fillMaxSize().background(c.bg)) {
                if (store.serverUrl.isBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                    ) {
                        ServerSetupScreen(store)
                        ToastOverlay(store, bottomPadding = 20.dp)
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            MapScreen(store)
                            if (store.page != GarpPage.MAP) {
                                Box(Modifier.fillMaxSize().background(c.bg)) {
                                    when (store.page) {
                                        GarpPage.ORDERS -> OrdersScreen(store)
                                        GarpPage.ANALYTICS -> AnalyticsScreen(store)
                                        GarpPage.ADD -> AddScreen(store)
                                        GarpPage.MAP -> {}
                                    }
                                }
                            }
                            ToastOverlay(store, bottomPadding = if (store.page == GarpPage.MAP) 20.dp else 86.dp)
                        }
                        if (store.page != GarpPage.MAP) {
                            GarpBottomBar(store)
                        }
                    }
                    SettingsDialog(store)
                }
                ConfirmDialog(store)
                DetailSheet(store)
            }

            LaunchedEffect(sharedText) {
                if (!sharedText.isNullOrBlank()) {
                    store.consumeSharedText(sharedText)
                    onSharedConsumed()
                }
            }

            BackHandler(enabled = store.serverUrl.isNotBlank() && store.page != GarpPage.MAP) {
                store.page = GarpPage.MAP
            }
        }
    }
}
