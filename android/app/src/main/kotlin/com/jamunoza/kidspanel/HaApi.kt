package com.jamunoza.kidspanel

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Entity(
    val id: String,
    val name: String,
    val domain: String,
    val state: String,
    val services: List<String>,
    val canDim: Boolean = false,
    val canColor: Boolean = false,
    val canTemp: Boolean = false,
    val brightnessPct: Int? = null,
    val rgb: Triple<Int, Int, Int>? = null,
    val position: Int? = null,
    val canPosition: Boolean = false,
    val canStop: Boolean = false,
)

data class Dashboard(val userName: String, val entities: List<Entity>)

class AuthException(message: String) : Exception(message)

/** Stores the server URL and tokens. */
class Session(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString("url", "") ?: ""
        set(v) = prefs.edit().putString("url", v).apply()
    var accessToken: String
        get() = prefs.getString("access", "") ?: ""
        set(v) = prefs.edit().putString("access", v).apply()
    var refreshToken: String
        get() = prefs.getString("refresh", "") ?: ""
        set(v) = prefs.edit().putString("refresh", v).apply()

    val loggedIn get() = baseUrl.isNotEmpty() && refreshToken.isNotEmpty()

    /** Drops the tokens but remembers the server URL. */
    fun clear() = prefs.edit().remove("access").remove("refresh").apply()
}

class HaApi(private val session: Session) {

    private val clientId get() = session.baseUrl.trimEnd('/') + "/"

    private fun normalize(url: String): String {
        var u = url.trim().trimEnd('/')
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
        return u
    }

    private fun request(
        path: String,
        method: String,
        body: String? = null,
        contentType: String = "application/json",
        bearer: String? = null,
    ): Pair<Int, String> {
        val conn = URL(session.baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 5000
        conn.readTimeout = 10000
        bearer?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val text = (if (code < 400) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }

    private fun form(vararg pairs: Pair<String, String>) =
        pairs.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v, "UTF-8") }

    suspend fun login(url: String, username: String, password: String) = withContext(Dispatchers.IO) {
        session.baseUrl = normalize(url)
        val flow = JSONObject(
            request(
                "/auth/login_flow", "POST",
                JSONObject()
                    .put("client_id", clientId)
                    .put("handler", JSONArray().put("homeassistant").put(JSONObject.NULL))
                    .put("redirect_uri", clientId).toString(),
            ).second,
        )
        val (_, res) = request(
            "/auth/login_flow/${flow.getString("flow_id")}", "POST",
            JSONObject().put("client_id", clientId)
                .put("username", username).put("password", password).toString(),
        )
        val result = JSONObject(res)
        if (result.optString("type") != "create_entry") throw AuthException("Usuario o contraseña incorrectos")
        val (code, tokenRes) = request(
            "/auth/token", "POST",
            form(
                "grant_type" to "authorization_code",
                "code" to result.getString("result"),
                "client_id" to clientId,
            ),
            "application/x-www-form-urlencoded",
        )
        if (code != 200) throw AuthException("No se pudo iniciar sesión")
        val tokens = JSONObject(tokenRes)
        session.accessToken = tokens.getString("access_token")
        session.refreshToken = tokens.getString("refresh_token")
    }

    private fun refresh() {
        val (code, res) = request(
            "/auth/token", "POST",
            form(
                "grant_type" to "refresh_token",
                "refresh_token" to session.refreshToken,
                "client_id" to clientId,
            ),
            "application/x-www-form-urlencoded",
        )
        // Only an explicit rejection ends the session; outages (e.g. HA restarting) must not log out.
        if (code == 400 || code == 401 || code == 403) throw AuthException("Sesión caducada")
        if (code != 200) throw Exception("Servidor no disponible ($code)")
        session.accessToken = JSONObject(res).getString("access_token")
    }

    /** Runs an authenticated request, refreshing the token once on 401. */
    private fun authed(path: String, method: String, body: String? = null): Pair<Int, String> {
        var r = request(path, method, body, bearer = session.accessToken)
        if (r.first == 401) {
            refresh()
            r = request(path, method, body, bearer = session.accessToken)
        }
        return r
    }

    suspend fun dashboard(): Dashboard = withContext(Dispatchers.IO) {
        val (code, text) = authed("/api/kids_panel/entities", "GET")
        if (code != 200) throw Exception("Error $code")
        val root = JSONObject(text)
        val arr = root.getJSONArray("entities")
        val list = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val s = o.getJSONArray("services")
            val rgbArr = o.optJSONArray("rgb_color")
            Entity(
                id = o.getString("entity_id"),
                name = o.getString("name"),
                domain = o.getString("domain"),
                state = o.getString("state"),
                services = (0 until s.length()).map(s::getString),
                canDim = o.optBoolean("can_dim"),
                canColor = o.optBoolean("can_color"),
                canTemp = o.optBoolean("can_temp"),
                brightnessPct = if (o.isNull("brightness_pct")) null else o.optInt("brightness_pct"),
                rgb = rgbArr?.let { r -> Triple(r.getInt(0), r.getInt(1), r.getInt(2)) },
                position = if (o.isNull("position")) null else o.optInt("position"),
                canPosition = o.optBoolean("can_position"),
                canStop = o.optBoolean("can_stop"),
            )
        }
        Dashboard(root.getJSONObject("user").optString("name"), list)
    }

    suspend fun callService(entityId: String, service: String, data: JSONObject? = null) =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("entity_id", entityId).put("service", service)
                .put("data", data ?: JSONObject()).toString()
            val (code, _) = authed("/api/kids_panel/call_service", "POST", body)
            if (code != 200) throw Exception("Error $code")
        }
}
