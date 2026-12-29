package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VeyraApp
import com.example.ui.VeyraViewModel
import com.example.ui.theme.VeyraTheme

class MainActivity : ComponentActivity() {
    private val viewModel: VeyraViewModel by viewModels {
        VeyraViewModel.factory((application as VeyraApplication).container)
    }

    private var externalMediaUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            VeyraTheme(
                themePreference = settings.themePreference,
                fontPreference = settings.fontPreference
            ) {
                VeyraApp(
                    viewModel = viewModel,
                    externalMediaUri = externalMediaUri,
                    onExternalUriConsumed = { externalMediaUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                externalMediaUri = uri
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.playback.persistCurrentPosition()
    }
}
