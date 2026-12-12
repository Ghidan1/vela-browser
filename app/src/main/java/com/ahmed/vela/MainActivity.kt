package com.ahmed.vela

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.ahmed.vela.browser.BrowserViewModel
import com.ahmed.vela.ui.BrowserScreen
import com.ahmed.vela.ui.VelaTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: BrowserViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[BrowserViewModel::class.java]
        viewModel.attachActivity(this)
        handleIntent(intent, isNew = savedInstanceState == null)

        setContent {
            val settings by viewModel.settings.collectAsState()
            VelaTheme(themeMode = settings.themeMode) {
                BrowserScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.attachActivity(this)
        handleIntent(intent, isNew = true)
    }

    override fun onPause() {
        super.onPause()
        viewModel.activeTab?.let { viewModel.captureThumbnail(it) }
    }

    /** Opens links/searches/shared text sent from other apps. */
    private fun handleIntent(intent: Intent?, isNew: Boolean) {
        if (intent == null || !isNew) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank() &&
                    (url.startsWith("http://") || url.startsWith("https://"))
                ) {
                    viewModel.openUrl(url)
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    viewModel.openUrl(
                        com.ahmed.vela.browser.UrlUtils.normalize(
                            text,
                            viewModel.settings.value.searchEngine
                        )
                    )
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra("query")
                if (!query.isNullOrBlank()) {
                    viewModel.openUrl(
                        com.ahmed.vela.browser.UrlUtils.normalize(
                            query,
                            viewModel.settings.value.searchEngine
                        )
                    )
                }
            }
        }
    }
}
