package com.reimp.music.data.download

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.reimp.music.data.innertube.InnertubeService
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Official Mornye v2 Gateway (`https://api.zarz.moe/v2`) signed session client:
 * - Bootstraps a session via `/bootstrap`
 * - If required, opens a visible in-app WebView challenge for the user to obtain a grant
 * - Exchanges the grant via `/session/exchange` and persists session_id + session_secret
 * - Auto-refreshes via `/session/refresh`
 * - Signs every `/tickets` and `/dl/...` request with `ZARZ-HMAC-V1`
 */
class ZarzSession(
    context: Context,
    val config: Config,
) {
    data class Config(
        val baseUrl: String = "https://api.zarz.moe/v2",
        val appVersion: String,
        val namespace: String = "zarz-v2",
        val platform: String = "extension",
        val scheme: String = "ZARZ-HMAC-V1",
        val headerPrefix: String = "X-Zarz-",
        val windowSeconds: Long = 300L,
        val bootstrapPath: String = "/bootstrap",
        val challengePath: String = "/challenge",
        val exchangePath: String = "/session/exchange",
        val refreshPath: String = "/session/refresh",
    )

    class VerifyRequired(message: String) : Exception(message)

    data class ApiResponse(val code: Int, val body: String) {
        val ok: Boolean get() = code in 200..299
        fun json(): JSONObject = runCatching { JSONObject(body) }.getOrDefault(JSONObject())
    }

    private val prefs = context.applicationContext.getSharedPreferences("reimp_zarz_sessions", Context.MODE_PRIVATE)
    private val key = "${config.namespace}|${config.appVersion}"
    private var record: JSONObject = runCatching {
        JSONObject(prefs.getString(key, null) ?: "{}")
    }.getOrDefault(JSONObject())

    private val installId: String
        get() = record.optString("install_id").ifBlank {
            hex(ByteArray(16).also { SecureRandom().nextBytes(it) }).also {
                record.put("install_id", it)
                save()
            }
        }

    val isAuthenticated: Boolean
        get() {
            if (record.optString("session_id").isBlank() || record.optString("session_secret").isBlank()) {
                return false
            }
            val exp = parseIsoMs(record.optString("expires_at")) ?: return true
            return System.currentTimeMillis() < exp
        }

    private fun save() {
        prefs.edit().putString(key, record.toString()).apply()
    }

    fun clear() {
        listOf("session_id", "session_secret", "expires_at", "refresh_after").forEach { record.remove(it) }
        save()
    }

    @Synchronized
    fun ensure(verify: (String) -> String?): Boolean {
        if (isAuthenticated) {
            refreshIfDue()
            return true
        }
        val boot = get(
            config.bootstrapPath,
            mapOf("install_id" to installId, "app_version" to config.appVersion),
        )
        if (!boot.ok) return false
        val data = boot.json()
        if (adopt(data)) return true

        val challengeId = data.optString("challenge_id").ifBlank { return false }
        val grant = verify(challengeUrl(challengeId)) ?: return false
        val exchange = postJson(
            path = config.exchangePath,
            body = JSONObject()
                .put("grant", grant)
                .put("install_id", installId)
                .put("app_version", config.appVersion)
                .put("platform", config.platform),
            signed = false,
        )
        if (!exchange.ok) return false
        return adopt(exchange.json())
    }

    private fun adopt(data: JSONObject): Boolean {
        val id = data.optString("session_id")
        val secret = data.optString("session_secret")
        if (id.isBlank() || secret.isBlank()) return false
        record.put("session_id", id)
        record.put("session_secret", secret)
        record.put("expires_at", data.optString("expires_at"))
        record.put("refresh_after", data.optString("refresh_after"))
        save()
        return true
    }

    fun challengeUrl(challengeId: String): String {
        val cb = Uri.parse(CALLBACK_URL).buildUpon()
            .appendQueryParameter("cb_version", "v2grant")
            .appendQueryParameter("state", config.namespace)
            .build()
            .toString()
        return Uri.parse(config.baseUrl + config.challengePath).buildUpon()
            .appendQueryParameter("id", challengeId)
            .appendQueryParameter("cb", cb)
            .build()
            .toString()
    }

    private fun refreshIfDue() {
        val due = parseIsoMs(record.optString("refresh_after"))
            ?: parseIsoMs(record.optString("expires_at"))?.minus(3_600_000L)
            ?: return
        if (System.currentTimeMillis() < due) return
        val res = runCatching {
            postJson(config.refreshPath, JSONObject().put("install_id", installId), signed = true)
        }.getOrNull()
        if (res != null && res.ok) adopt(res.json())
    }

    fun post(
        path: String,
        body: JSONObject,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResponse {
        if (!isAuthenticated) throw VerifyRequired("Mornye session not verified")
        val res = postJson(path, body, signed = true, extraHeaders = extraHeaders)
        if (res.code == 401 || res.code == 428) {
            val j = res.json()
            if (j.optString("origin") != "provider") {
                clear()
                throw VerifyRequired(j.optString("code").ifBlank { "HTTP ${res.code}" })
            }
        }
        return res
    }

    fun mintTicket(provider: String, resource: String, type: String = "track"): String {
        val hash = sha256Hex("$provider:$type:${resource.lowercase(Locale.US)}")
        val res = post(
            path = "/tickets",
            body = JSONObject()
                .put("capability", "download_ticket")
                .put("provider", provider)
                .put("resource_hash", hash),
        )
        if (!res.ok) {
            throw IllegalStateException("Mornye ticket HTTP ${res.code}: ${res.body.take(140)}")
        }
        val j = res.json()
        return j.optString("ticket_id").ifBlank { j.optString("ticket") }
            .ifBlank { throw IllegalStateException("Mornye ticket missing in response") }
    }

    private fun get(path: String, query: Map<String, String>): ApiResponse {
        val url = Uri.parse(config.baseUrl + path).buildUpon().apply {
            query.forEach { (k, v) -> appendQueryParameter(k, v) }
        }.build()
        val req = Request.Builder()
            .url(url.toString())
            .get()
            .headers(baseHeaders())
            .build()
        return execute(req)
    }

    private fun postJson(
        path: String,
        body: JSONObject,
        signed: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
    ): ApiResponse {
        val bytes = body.toString().toByteArray(Charsets.UTF_8)
        val builder = Request.Builder()
            .url(config.baseUrl + path)
            .post(bytes.toRequestBody("application/json".toMediaType()))
            .headers(baseHeaders())
        if (signed) {
            signHeaders("POST", path, bytes).forEach { (k, v) -> builder.header(k, v) }
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }
        return execute(builder.build())
    }

    private fun baseHeaders(): Headers = Headers.Builder()
        .add("Accept", "application/json")
        .add("User-Agent", "SpotiFLAC-Mobile/${config.appVersion}")
        .build()

    private fun execute(req: Request): ApiResponse =
        InnertubeService.httpClient.newCall(req).execute().use { res ->
            ApiResponse(res.code, res.body?.string().orEmpty())
        }

    private fun signHeaders(method: String, path: String, body: ByteArray): Map<String, String> {
        val nowMs = System.currentTimeMillis()
        val sessionId = record.optString("session_id")
        val secret = record.optString("session_secret")
        val nonce = randomHex(12)
        val ts = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(nowMs))
        val bodyHash = sha256Hex(body)
        val window = nowMs / 1000L / config.windowSeconds
        val rollingKey = b64Url(hmacSha256(secret.toByteArray(Charsets.UTF_8), "$window:$sessionId".toByteArray(Charsets.UTF_8)))
        val signedPath = URI(config.baseUrl + path).rawPath.orEmpty()
        val canonical = listOf(
            config.scheme,
            method,
            signedPath,
            "",
            bodyHash,
            ts,
            nonce,
            sessionId,
            config.appVersion,
            config.platform,
        ).joinToString("\n")
        val signature = b64Url(hmacSha256(rollingKey.toByteArray(Charsets.UTF_8), canonical.toByteArray(Charsets.UTF_8)))
        val p = config.headerPrefix
        return mapOf(
            "${p}Session" to sessionId,
            "${p}Timestamp" to ts,
            "${p}Nonce" to nonce,
            "${p}Body-Sha256" to bodyHash,
            "${p}Signature" to signature,
            "${p}App-Version" to config.appVersion,
            "${p}Platform" to config.platform,
        )
    }

    companion object {
        const val CALLBACK_URL = "http://127.0.0.1/reimp-zarz-grant"

        private fun hmacSha256(key: ByteArray, msg: ByteArray): ByteArray =
            Mac.getInstance("HmacSHA256").apply {
                init(SecretKeySpec(key, "HmacSHA256"))
            }.doFinal(msg)

        private fun b64Url(bytes: ByteArray): String =
            Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

        fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

        fun sha256Hex(bytes: ByteArray): String =
            hex(MessageDigest.getInstance("SHA-256").digest(bytes))

        fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

        private fun randomHex(byteCount: Int): String =
            hex(ByteArray(byteCount).also { SecureRandom().nextBytes(it) })

        private fun parseIsoMs(value: String): Long? =
            if (value.isBlank()) null else runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
    }
}
