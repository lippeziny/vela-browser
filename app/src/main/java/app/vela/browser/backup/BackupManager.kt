// language: Kotlin, file: BackupManager.kt
package app.vela.browser.backup

import app.vela.browser.data.db.BookmarkEntity
import app.vela.browser.data.db.CosmeticRuleEntity
import app.vela.browser.data.db.HistoryEntity
import app.vela.browser.data.db.SiteRuleEntity
import app.vela.browser.data.db.UserscriptEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.data.db.WebAppEntity
import app.vela.browser.data.db.WorkspaceEntity
import app.vela.browser.data.prefs.PrefKeys
import app.vela.browser.data.prefs.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted backup/restore.
 *
 * Format: magic "VELA1" | salt(16) | iv(12) | AES-256-GCM ciphertext+tag
 * Key: PBKDF2-HMAC-SHA256(password, salt, 200000 iterations, 256 bits).
 * Cookies, private sessions, PIN hashes and web-app PINs are never included.
 */
class BackupManager(
    private val db: VelaDatabase,
    private val settingsStore: SettingsStore
) {
    data class BackupResult(val ok: Boolean, val message: String, val items: Int = 0)

    suspend fun buildPayload(): JSONObject {
        val payload = JSONObject()
        payload.put("format", "vela-backup")
        payload.put("version", 1)
        payload.put("exportedAt", System.currentTimeMillis())

        val allWorkspaces = db.workspaceDao().getAll()
        val workspaces = JSONArray()
        for (w in allWorkspaces) {
            workspaces.put(
                JSONObject()
                    .put("id", w.id)
                    .put("name", w.name)
                    .put("icon", w.icon)
                    .put("color", w.color)
                    .put("order", w.order)
                    .put("contextId", w.contextId)
            )
        }
        payload.put("workspaces", workspaces)

        for (w in allWorkspaces) {
            val bmFlow = JSONArray()
            for (b in db.bookmarkDao().getAllByWorkspace(w.id)) {
                bmFlow.put(
                    JSONObject()
                        .put("id", b.id)
                        .put("workspaceId", b.workspaceId)
                        .put("title", b.title)
                        .put("url", b.url)
                        .put("folder", b.folder)
                        .put("tags", b.tags)
                        .put("faviconUrl", b.faviconUrl ?: "")
                        .put("createdAt", b.createdAt)
                        .put("order", b.order)
                )
            }
            payload.put("bookmarks_" + w.id, bmFlow)
        }

        val history = JSONArray()
        for (w in allWorkspaces) {
            val visits = db.historyDao().getAllByWorkspace(w.id)
            for (h in visits) {
                history.put(
                    JSONObject()
                        .put("workspaceId", h.workspaceId)
                        .put("url", h.url)
                        .put("title", h.title)
                        .put("visitedAt", h.visitedAt)
                        .put("visitCount", h.visitCount)
                )
            }
        }
        payload.put("history", history)

        val scripts = JSONArray()
        for (s in db.userscriptDao().getAll()) {
            scripts.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("description", s.description)
                    .put("matches", s.matches)
                    .put("code", s.code)
                    .put("enabled", s.enabled)
                    .put("runAt", s.runAt)
            )
        }
        payload.put("userscripts", scripts)

        val rules = JSONArray()
        for (r in db.cosmeticRuleDao().getAllEnabled()) {
            rules.put(
                JSONObject()
                    .put("domain", r.domain)
                    .put("selector", r.selector)
                    .put("enabled", r.enabled)
                    .put("workspaceId", r.workspaceId)
            )
        }
        payload.put("cosmeticRules", rules)

        val siteRules = JSONArray()
        for (r in db.siteRuleDao().getAll()) {
            siteRules.put(
                JSONObject()
                    .put("host", r.host)
                    .put("allowJs", r.allowJs ?: JSONObject.NULL)
                    .put("trackingProtection", r.trackingProtection ?: JSONObject.NULL)
                    .put("notifications", r.notifications ?: JSONObject.NULL)
                    .put("location", r.location ?: JSONObject.NULL)
                    .put("cameraMic", r.cameraMic ?: JSONObject.NULL)
                    .put("autoplay", r.autoplay ?: JSONObject.NULL)
                    .put("cookieBanner", r.cookieBanner ?: JSONObject.NULL)
            )
        }
        payload.put("siteRules", siteRules)

        val webApps = JSONArray()
        for (a in db.webAppDao().getAll()) {
            webApps.put(
                JSONObject()
                    .put("id", a.id)
                    .put("name", a.name)
                    .put("url", a.url)
                    .put("iconColor", a.iconColor)
                    .put("contextId", a.contextId)
                    .put("kiosk", a.kiosk)
                    .put("showNavBar", a.showNavBar)
                    .put("allowJs", a.allowJs)
                    .put("allowNotifications", a.allowNotifications)
                    .put("allowLocation", a.allowLocation)
                    .put("allowCameraMic", a.allowCameraMic)
            )
        }
        payload.put("webApps", webApps)

        val s = settingsStore.flow.first()
        payload.put(
            "settings",
            JSONObject()
                .put("themeMode", s.themeMode)
                .put("homepage", s.homepage)
                .put("searchEngine", s.searchEngine)
                .put("customSearchUrl", s.customSearchUrl)
                .put("httpsOnly", s.httpsOnly)
                .put("dohMode", s.dohMode)
                .put("dohUri", s.dohUri)
                .put("etpLevel", s.etpLevel)
                .put("cookieBehavior", s.cookieBehavior)
                .put("cookieBannerMode", s.cookieBannerMode)
                .put("fingerprintingProtection", s.fingerprintingProtection)
                .put("gpc", s.gpc)
                .put("askBeforeOpenExternal", s.askBeforeOpenExternal)
                .put("tabLayout", s.tabLayout)
                .put("uiDensity", s.uiDensity)
                .put("readerFontSize", s.readerFontSize)
                .put("readerLineHeight", s.readerLineHeight)
                .put("readerTheme", s.readerTheme)
                .put("ttsRate", s.ttsRate)
                .put("homeWidgets", s.homeWidgets)
                .put("swipeLeftAction", s.swipeLeftAction)
                .put("swipeRightAction", s.swipeRightAction)
                .put("swipeUpAction", s.swipeUpAction)
                .put("swipeDownAction", s.swipeDownAction)
        )
        return payload
    }

    suspend fun exportEncrypted(password: String, output: OutputStream): BackupResult = withContext(Dispatchers.IO) {
        if (password.length < 8) return@withContext BackupResult(false, "Use uma senha com pelo menos 8 caracteres.")
        try {
            val plain = buildPayload().toString().toByteArray(Charsets.UTF_8)
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plain)
            output.write("VELA1".toByteArray(Charsets.US_ASCII))
            output.write(salt)
            output.write(iv)
            output.write(encrypted)
            output.flush()
            BackupResult(true, "Backup criptografado gerado (${encrypted.size + 32} bytes).")
        } catch (e: Exception) {
            BackupResult(false, "Falha ao exportar: ${e.message}")
        }
    }

    suspend fun importEncrypted(password: String, input: InputStream): BackupResult = withContext(Dispatchers.IO) {
        try {
            val all = input.readBytes()
            if (all.size < 5 + 16 + 12 + 16) return@withContext BackupResult(false, "Arquivo de backup inválido ou truncado.")
            if (String(all, 0, 5, Charsets.US_ASCII) != "VELA1") return@withContext BackupResult(false, "Arquivo não é um backup do Vela.")
            val salt = all.copyOfRange(5, 21)
            val iv = all.copyOfRange(21, 33)
            val ciphertext = all.copyOfRange(33, all.size)
            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val plain = try {
                cipher.doFinal(ciphertext)
            } catch (e: Exception) {
                return@withContext BackupResult(false, "Senha incorreta ou backup corrompido (autenticação falhou).")
            }
            val payload = JSONObject(String(plain, Charsets.UTF_8))
            if (payload.optString("format") != "vela-backup") return@withContext BackupResult(false, "Formato de backup desconhecido.")
            val count = withContext(Dispatchers.Main) { restore(payload) }
            BackupResult(true, "Backup restaurado: $count itens.", count)
        } catch (e: JSONException) {
            BackupResult(false, "Conteúdo do backup inválido: ${e.message}")
        } catch (e: Exception) {
            BackupResult(false, "Falha ao importar: ${e.message}")
        }
    }

    private suspend fun restore(payload: JSONObject): Int {
        var count = 0
        payload.optJSONArray("workspaces")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                if (id.isBlank()) continue
                db.workspaceDao().upsert(
                    WorkspaceEntity(
                        id = id,
                        name = o.optString("name", id),
                        icon = o.optString("icon", "person"),
                        color = o.optLong("color", 0xFF5EEAD4),
                        order = o.optInt("order", 0),
                        contextId = o.optString("contextId", "vela-ws-$id")
                    )
                )
                count++
            }
        }
        val workspaces = db.workspaceDao().getAll()
        for (w in workspaces) {
            val arr = payload.optJSONArray("bookmarks_" + w.id) ?: continue
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val url = o.optString("url")
                if (url.isBlank()) continue
                db.bookmarkDao().upsert(
                    BookmarkEntity(
                        id = o.optString("id", "bm-" + System.currentTimeMillis() + "-$i"),
                        workspaceId = w.id,
                        title = o.optString("title", url),
                        url = url,
                        folder = o.optString("folder", ""),
                        tags = o.optString("tags", ""),
                        faviconUrl = o.optString("faviconUrl").ifBlank { null },
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        order = o.optInt("order", 0)
                    )
                )
                count++
            }
        }
        payload.optJSONArray("history")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val url = o.optString("url")
                val ws = o.optString("workspaceId", "personal")
                if (url.isBlank() || db.workspaceDao().getById(ws) == null) continue
                db.historyDao().insert(
                    HistoryEntity(
                        workspaceId = ws,
                        url = url,
                        title = o.optString("title", url),
                        visitedAt = o.optLong("visitedAt", System.currentTimeMillis()),
                        visitCount = o.optInt("visitCount", 1)
                    )
                )
                count++
            }
        }
        payload.optJSONArray("userscripts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                db.userscriptDao().upsert(
                    UserscriptEntity(
                        id = o.optString("id", "us-" + i + "-" + System.currentTimeMillis()),
                        name = o.optString("name", "Userscript"),
                        description = o.optString("description", ""),
                        matches = o.optString("matches", ""),
                        code = o.optString("code", ""),
                        enabled = o.optBoolean("enabled", true),
                        runAt = o.optString("runAt", "document_idle")
                    )
                )
                count++
            }
        }
        payload.optJSONArray("cosmeticRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val selector = o.optString("selector")
                if (selector.isBlank()) continue
                db.cosmeticRuleDao().upsert(
                    CosmeticRuleEntity(
                        domain = o.optString("domain", ""),
                        selector = selector,
                        enabled = o.optBoolean("enabled", true),
                        workspaceId = o.optString("workspaceId", "")
                    )
                )
                count++
            }
        }
        payload.optJSONArray("siteRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val host = o.optString("host")
                if (host.isBlank()) continue
                db.siteRuleDao().upsert(
                    SiteRuleEntity(
                        host = host,
                        allowJs = o.optNullableBool("allowJs"),
                        trackingProtection = o.optNullableBool("trackingProtection"),
                        notifications = o.optNullableInt("notifications"),
                        location = o.optNullableInt("location"),
                        cameraMic = o.optNullableInt("cameraMic"),
                        autoplay = o.optNullableInt("autoplay"),
                        cookieBanner = o.optNullableInt("cookieBanner")
                    )
                )
                count++
            }
        }
        payload.optJSONArray("webApps")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val url = o.optString("url")
                if (url.isBlank()) continue
                val id = o.optString("id", "wa-" + i)
                db.webAppDao().upsert(
                    WebAppEntity(
                        id = id,
                        name = o.optString("name", url),
                        url = url,
                        iconColor = o.optLong("iconColor", 0xFF5EEAD4),
                        contextId = o.optString("contextId", "vela-webapp-$id"),
                        kiosk = o.optBoolean("kiosk", true),
                        showNavBar = o.optBoolean("showNavBar", true),
                        allowJs = o.optBoolean("allowJs", true),
                        allowNotifications = o.optBoolean("allowNotifications", false),
                        allowLocation = o.optBoolean("allowLocation", false),
                        allowCameraMic = o.optBoolean("allowCameraMic", false)
                    )
                )
                count++
            }
        }
        payload.optJSONObject("settings")?.let { o ->
            settingsStore.update { prefs ->
                if (o.has("themeMode")) prefs[PrefKeys.themeMode] = o.optString("themeMode", "dark")
                if (o.has("homepage")) prefs[PrefKeys.homepage] = o.optString("homepage", "vela://home")
                if (o.has("searchEngine")) prefs[PrefKeys.searchEngine] = o.optString("searchEngine", "duckduckgo")
                if (o.has("customSearchUrl")) prefs[PrefKeys.customSearchUrl] = o.optString("customSearchUrl")
                if (o.has("httpsOnly")) prefs[PrefKeys.httpsOnly] = o.optBoolean("httpsOnly", true)
                if (o.has("dohMode")) prefs[PrefKeys.dohMode] = o.optInt("dohMode", 2)
                if (o.has("dohUri")) prefs[PrefKeys.dohUri] = o.optString("dohUri")
                if (o.has("etpLevel")) prefs[PrefKeys.etpLevel] = o.optInt("etpLevel", 1)
                if (o.has("cookieBehavior")) prefs[PrefKeys.cookieBehavior] = o.optInt("cookieBehavior", 5)
                if (o.has("cookieBannerMode")) prefs[PrefKeys.cookieBannerMode] = o.optInt("cookieBannerMode", 1)
                if (o.has("fingerprintingProtection")) prefs[PrefKeys.fingerprintingProtection] = o.optBoolean("fingerprintingProtection", true)
                if (o.has("gpc")) prefs[PrefKeys.gpc] = o.optBoolean("gpc", true)
                if (o.has("askBeforeOpenExternal")) prefs[PrefKeys.askBeforeOpenExternal] = o.optBoolean("askBeforeOpenExternal", true)
                if (o.has("tabLayout")) prefs[PrefKeys.tabLayout] = o.optString("tabLayout", "list")
                if (o.has("uiDensity")) prefs[PrefKeys.uiDensity] = o.optString("uiDensity", "comfortable")
                if (o.has("readerFontSize")) prefs[PrefKeys.readerFontSize] = o.optDouble("readerFontSize", 18.0).toFloat()
                if (o.has("readerLineHeight")) prefs[PrefKeys.readerLineHeight] = o.optDouble("readerLineHeight", 1.6).toFloat()
                if (o.has("readerTheme")) prefs[PrefKeys.readerTheme] = o.optString("readerTheme", "dark")
                if (o.has("ttsRate")) prefs[PrefKeys.ttsRate] = o.optDouble("ttsRate", 1.0).toFloat()
                if (o.has("homeWidgets")) prefs[PrefKeys.homeWidgets] = o.optString("homeWidgets")
                if (o.has("swipeLeftAction")) prefs[PrefKeys.swipeLeftAction] = o.optString("swipeLeftAction", "back")
                if (o.has("swipeRightAction")) prefs[PrefKeys.swipeRightAction] = o.optString("swipeRightAction", "forward")
                if (o.has("swipeUpAction")) prefs[PrefKeys.swipeUpAction] = o.optString("swipeUpAction", "tabs")
                if (o.has("swipeDownAction")) prefs[PrefKeys.swipeDownAction] = o.optString("swipeDownAction", "none")
            }
            count++
        }
        return count
    }

    private fun JSONObject.optNullableBool(key: String): Boolean? =
        if (!has(key) || isNull(key)) null else optBoolean(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 200_000, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }
}
