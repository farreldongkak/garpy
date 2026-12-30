package com.garp.tracker

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {

    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // A recreated process is handed the original ACTION_SEND intent again;
        // only a genuinely new share (before rotation/process death) may be consumed.
        if (savedInstanceState == null) {
            handleShareIntent(intent, prefs)
        }

        setContent {
            val store = remember { GarpStore(applicationContext) }
            LaunchedEffect(Unit) { store.start() }
            DisposableEffect(Unit) {
                onDispose { store.stop() }
            }

            val dark = store.darkTheme
            val view = LocalView.current
            LaunchedEffect(dark) {
                val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            GarpApp(
                store = store,
                sharedText = sharedText,
                onSharedConsumed = { sharedText = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent, getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    private fun handleShareIntent(intent: Intent?, prefs: SharedPreferences) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isEmpty()) return
        val extracted = extractGrabUrl(text) ?: return

        // Guard against the same share being replayed on process death / activity recreate.
        val consumed = prefs.getString(KEY_LAST_SHARED_LINK, null)
        if (consumed == extracted) return
        prefs.edit().putString(KEY_LAST_SHARED_LINK, extracted).apply()

        sharedText = text
    }

    companion object {
        private const val PREFS_NAME = "garp_prefs"
        private const val KEY_LAST_SHARED_LINK = "last_shared_link"
    }
}
