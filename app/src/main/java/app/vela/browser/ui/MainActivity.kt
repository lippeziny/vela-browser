// language: Kotlin, file: MainActivity.kt
package app.vela.browser.ui

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.vela.browser.core.VelaApplication
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.ui.theme.VelaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph get() = (application as VelaApplication).graph
    private var pendingUrl: String? = null
    private val requestPipAction: () -> Unit = { enterPip() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.vela.browser.core.Diagnostics.log(this, "MainActivity.onCreate")
        graph.currentActivity = this
        graph.requestPip = requestPipAction
        handleIntent(intent)
        setContent {
            val settings by graph.settings.flow.collectAsState(initial = SettingsData())
            VelaTheme(themeMode = settings.themeMode) {
                var ready by remember { mutableStateOf(graph.bootstrapped) }
                LaunchedEffect(Unit) {
                    graph.bootstrap()
                    val url = pendingUrl
                    pendingUrl = null
                    if (!url.isNullOrBlank()) graph.tabs.openNewTab(url, true)
                    ready = true
                    if (graph.latestSettings.autoUpdateCheck) graph.updates.check(false)
                }
                if (ready) {
                    VelaApp(graph = graph)
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        graph.currentActivity = this
        graph.requestPip = requestPipAction
    }

    override fun onPause() {
        super.onPause()
        if (graph.currentActivity === this) graph.currentActivity = null
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        graph.setPipMode(isInPictureInPictureMode)
        graph.engine.notifyPipMode(isInPictureInPictureMode)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (graph.requestPip === requestPipAction) graph.requestPip = null
        if (isFinishing && graph.bootstrapped && graph.latestSettings.clearOnExit) {
            graph.engine.clearAllData()
            graph.scope.launch {
                try {
                    graph.db.workspaceDao().getAll().forEach { ws -> graph.db.historyDao().clear(ws.id) }
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
        val url = pendingUrl
        if (url != null && graph.bootstrapped) {
            pendingUrl = null
            graph.scope.launch { graph.tabs.openNewTab(url, true) }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        graph.engine.onAndroidPermissionResult(requestCode, grantResults)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString
            if (!data.isNullOrBlank() && (data.startsWith("http://") || data.startsWith("https://"))) {
                pendingUrl = data
            }
        }
    }
}
