// language: Kotlin, file: WebAppActivity.kt
package app.vela.browser.webapps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.vela.browser.core.VelaApplication
import app.vela.browser.data.db.WebAppEntity
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.engine.PageState
import app.vela.browser.engine.VelaSession
import app.vela.browser.ui.screens.GeckoHost
import app.vela.browser.ui.theme.VelaTheme
import kotlinx.coroutines.flow.MutableStateFlow

class WebAppActivity : ComponentActivity() {
    companion object {
        const val EXTRA_APP_ID = "app_id"
    }

    private val graph get() = (application as VelaApplication).graph

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        graph.currentActivity = this
        val appId = intent.getStringExtra(EXTRA_APP_ID)
        setContent {
            val settings by graph.settings.flow.collectAsState(initial = SettingsData())
            VelaTheme(themeMode = settings.themeMode) {
                var ready by remember { mutableStateOf(false) }
                var app by remember { mutableStateOf<WebAppEntity?>(null) }
                var session by remember { mutableStateOf<VelaSession?>(null) }
                var unlocked by remember { mutableStateOf(false) }
                var pin by remember { mutableStateOf("") }
                var pinError by remember { mutableStateOf("") }
                val pageFlow = remember(session) { session?.state ?: MutableStateFlow(PageState()) }
                val page by pageFlow.collectAsState()

                LaunchedEffect(appId) {
                    graph.bootstrap()
                    val loaded = if (appId != null) graph.webApps.get(appId) else null
                    app = loaded
                    if (loaded != null) {
                        val s = graph.engine.createSession(
                            tabId = "wa-" + loaded.id,
                            workspaceId = "webapp",
                            privateMode = false,
                            contextId = loaded.contextId,
                            url = loaded.url,
                            jsEnabled = loaded.allowJs
                        )
                        session = s
                        unlocked = loaded.pinHash == null
                    }
                    ready = true
                }

                DisposableEffect(Unit) {
                    onDispose { session?.close() }
                }

                val current = app
                if (!ready) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                } else if (current == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Web app não encontrada.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { finish() }) { Text("Fechar") }
                    }
                } else if (!unlocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text(current.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("PIN") },
                            singleLine = true
                        )
                        if (pinError.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(pinError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (graph.webApps.verifyPin(current, pin)) {
                                    unlocked = true
                                    pinError = ""
                                } else {
                                    pinError = "PIN incorreto."
                                }
                            }) { Text("Desbloquear") }
                            Button(onClick = { finish() }) { Text("Sair") }
                        }
                    }
                } else {
                    BackHandler(enabled = current.kiosk) { session?.goBack() }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        GeckoHost(session?.session, Modifier.fillMaxSize())
                        if (!current.kiosk || current.showNavBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    current.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { session?.reload() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Recarregar", tint = MaterialTheme.colorScheme.onBackground)
                                }
                                if (!current.kiosk) {
                                    IconButton(onClick = { finish() }) {
                                        Icon(Icons.Default.Close, contentDescription = "Fechar", tint = MaterialTheme.colorScheme.onBackground)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        graph.currentActivity = this
    }

    override fun onPause() {
        super.onPause()
        if (graph.currentActivity === this) graph.currentActivity = null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        graph.engine.onAndroidPermissionResult(requestCode, grantResults)
    }
}
