// language: Kotlin, file: UserscriptManager.kt
package app.vela.browser.scripts

import android.net.Uri
import app.vela.browser.data.db.UserscriptEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.engine.BridgeManager
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.GeckoSession
import java.util.UUID

class UserscriptManager(private val db: VelaDatabase) {
    val scripts: Flow<List<UserscriptEntity>> = db.userscriptDao().observeAll()

    suspend fun save(entity: UserscriptEntity) = db.userscriptDao().upsert(entity)

    suspend fun delete(id: String) = db.userscriptDao().delete(id)

    /** Parses a Greasemonkey/Tampermonkey header into a local entity. */
    fun parse(code: String): UserscriptEntity {
        val name = meta(code, "name") ?: "Userscript " + UUID.randomUUID().toString().take(4)
        val description = meta(code, "description") ?: ""
        val matches = mutableListOf<String>()
        headerLines(code).forEach { line ->
            when {
                line.startsWith("@match") -> matches.add(line.removePrefix("@match").trim())
                line.startsWith("@include") -> matches.add(line.removePrefix("@include").trim())
            }
        }
        val runAt = meta(code, "run-at") ?: "document_idle"
        return UserscriptEntity(
            id = "us-" + UUID.randomUUID().toString().take(8),
            name = name,
            description = description,
            matches = matches.distinct().joinToString("\n"),
            code = code,
            enabled = true,
            runAt = runAt
        )
    }

    private fun headerLines(code: String): List<String> {
        val start = code.indexOf("==UserScript==")
        val end = code.indexOf("==/UserScript==")
        if (start < 0 || end < 0 || end <= start) return emptyList()
        return code.substring(start + "==UserScript==".length, end).lines().map { it.trim() }.filter { it.startsWith("@") }
    }

    private fun meta(code: String, key: String): String? {
        val prefix = "@$key"
        return headerLines(code).firstOrNull { it == prefix || it.startsWith("$prefix ") || it.startsWith("$prefix\t") }
            ?.substring(prefix.length)?.trim()?.ifBlank { null }
    }

    /** Simple Greasemonkey-style pattern matcher: supports * and @include regexes. */
    fun matchesUrl(pattern: String, url: String): Boolean {
        val p = pattern.trim()
        if (p.isEmpty()) return false
        if (p.startsWith("/") && p.endsWith("/") && p.length > 2) {
            return try {
                Regex(p.substring(1, p.length - 1)).containsMatchIn(url)
            } catch (_: Exception) {
                false
            }
        }
        if (p == "<all_urls>" || p == "*://*/*") return url.startsWith("http://") || url.startsWith("https://")
        val regex = buildString {
            append("^")
            for (ch in p) {
                when (ch) {
                    '*' -> append(".*")
                    '.', '+', '?', '^', '$', '{', '}', '(', ')', '|', '[', ']', '\\' -> append("\\").append(ch)
                    else -> append(ch)
                }
            }
            append("$")
        }
        return try {
            Regex(regex).matches(url)
        } catch (_: Exception) {
            false
        }
    }

    private fun hostMatches(pattern: String, url: String): Boolean = matchesUrl(pattern, url)

    /** Returns scripts that match the URL. Scripts without patterns never auto-run. */
    suspend fun matching(url: String): List<UserscriptEntity> =
        db.userscriptDao().getAllEnabled().filter { script ->
            script.matches.lines().map { it.trim() }.filter { it.isNotEmpty() }
                .any { matchesUrl(it, url) }
        }

    /** Injects matching scripts via the bridge. Returns how many ran. */
    suspend fun injectFor(session: GeckoSession, url: String, bridge: BridgeManager): Int {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return 0
        val list = matching(url)
        var count = 0
        for (script in list) {
            val wrapped = "try {\n${stripHeader(script.code)}\n} catch (e) { console.error('Vela userscript', e); }"
            val res = bridge.eval(session, wrapped, raw = true, timeoutMs = 8000)
            if (res?.optBoolean("ok", false) == true) count++
        }
        return count
    }

    private fun stripHeader(code: String): String {
        val end = code.indexOf("==/UserScript==")
        return if (end >= 0) code.substring(end + "==/UserScript==".length).trimStart('\n', '\r') else code
    }

    fun toJson(list: List<UserscriptEntity>): String {
        val arr = JSONArray()
        for (s in list) {
            arr.put(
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
        return arr.toString(2)
    }

    suspend fun importJson(json: String): Int {
        return try {
            val arr = JSONArray(json)
            var count = 0
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val code = o.optString("code", "")
                if (code.isBlank()) continue
                val parsed = parse(code)
                db.userscriptDao().upsert(
                    parsed.copy(
                        id = o.optString("id", parsed.id),
                        name = o.optString("name", parsed.name),
                        description = o.optString("description", parsed.description),
                        matches = o.optString("matches", parsed.matches),
                        enabled = o.optBoolean("enabled", true),
                        runAt = o.optString("runAt", parsed.runAt),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                count++
            }
            count
        } catch (_: Exception) {
            0
        }
    }
}
