package com.garp.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
                            AnimatedContent(
                                targetState = store.page,
                                transitionSpec = {
                                    val forward = targetState.ordinal > initialState.ordinal
                                    (fadeIn(tween(220)) + slideInVertically(tween(260)) { if (forward) it / 24 else -it / 24 }) togetherWith
                                        (fadeOut(tween(150)) + slideOutVertically(tween(180)) { if (forward) -it / 36 else it / 36 })
                                },
                                modifier = Modifier.fillMaxSize(),
                                label = "garpPage",
                            ) { targetPage ->
                                if (targetPage == GarpPage.MAP) {
                                    Box(Modifier.fillMaxSize())
                                } else {
                                    Box(Modifier.fillMaxSize().background(c.bg)) {
                                        when (targetPage) {
                                            GarpPage.ORDERS -> OrdersScreen(store)
                                            GarpPage.ANALYTICS -> AnalyticsScreen(store)
                                            GarpPage.ADD -> AddScreen(store)
                                            GarpPage.MAP -> {}
                                        }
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
