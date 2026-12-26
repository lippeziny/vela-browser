// language: Kotlin, file: VelaApp.kt
package app.vela.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.vela.browser.core.AppGraph
import app.vela.browser.ui.screens.AiScreen
import app.vela.browser.ui.screens.BackupScreen
import app.vela.browser.ui.screens.BookmarksScreen
import app.vela.browser.ui.screens.BrowserScreen
import app.vela.browser.ui.screens.CosmeticRulesScreen
import app.vela.browser.ui.screens.DownloadsScreen
import app.vela.browser.ui.screens.ExtensionsScreen
import app.vela.browser.ui.screens.GesturesScreen
import app.vela.browser.ui.screens.HistoryScreen
import app.vela.browser.ui.screens.LibraryScreen
import app.vela.browser.ui.screens.MenuScreen
import app.vela.browser.ui.screens.PasswordsScreen
import app.vela.browser.ui.screens.PrivacyScreen
import app.vela.browser.ui.screens.SettingsScreen
import app.vela.browser.ui.screens.TabsScreen
import app.vela.browser.ui.screens.UpdateDialog
import app.vela.browser.ui.screens.UpdateScreen
import app.vela.browser.ui.screens.UserscriptsScreen
import app.vela.browser.update.UpdateState
import app.vela.browser.ui.screens.WebAppsScreen
import app.vela.browser.ui.screens.WorkspacesScreen
import app.vela.browser.ui.screens.QrScreen
import app.vela.browser.ui.screens.TranslateScreen

@Composable
fun VelaApp(graph: AppGraph) {
    var route by rememberSaveable { mutableStateOf("browser") }
    val stack = remember { mutableStateListOf<String>() }
    val go: (String) -> Unit = { target ->
        if (target != route) {
            stack.add(route)
            route = target
        }
    }
    val back: () -> Unit = {
        route = if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else "browser"
    }
    val openUrl: (String) -> Unit = { url ->
        if (url.isNotBlank()) graph.tabs.openNewTab(url, true)
        stack.clear()
        route = "browser"
    }
    val pipMode by graph.pipMode.collectAsState()
    LaunchedEffect(pipMode) {
        if (pipMode) {
            stack.clear()
            route = "browser"
        }
    }
    BackHandler(enabled = !pipMode && route != "browser") { back() }
    val updateState by graph.updates.state.collectAsState()

    Box(Modifier.fillMaxSize()) {
        if (pipMode) {
            BrowserScreen(graph, go, pip = true)
        } else {
            when (route) {
                "menu" -> {
                    BrowserScreen(graph, go)
                    MenuScreen(graph, go, back)
                }
                "tabs" -> TabsScreen(graph, back)
                "workspaces" -> WorkspacesScreen(graph, back)
                "history" -> HistoryScreen(graph, openUrl, back)
                "bookmarks" -> BookmarksScreen(graph, openUrl, back)
                "downloads" -> DownloadsScreen(graph, back)
                "library" -> LibraryScreen(graph, openUrl, back)
                "settings" -> SettingsScreen(graph, go, back)
                "privacy" -> PrivacyScreen(graph, back)
                "userscripts" -> UserscriptsScreen(graph, back)
                "cosmetic" -> CosmeticRulesScreen(graph, back)
                "extensions" -> ExtensionsScreen(graph, back)
                "webapps" -> WebAppsScreen(graph, back)
                "backup" -> BackupScreen(graph, back)
                "passwords" -> PasswordsScreen(graph, back)
                "ai" -> AiScreen(graph, back)
                "gestures" -> GesturesScreen(graph, back)
                "translate" -> TranslateScreen(graph, back)
                "qr" -> QrScreen(graph, openUrl, back)
                "updates" -> UpdateScreen(graph, back)
                else -> BrowserScreen(graph, go)
            }
            if (updateState is UpdateState.Available) {
                UpdateDialog(graph) { graph.updates.dismiss() }
            }
        }
    }
}
