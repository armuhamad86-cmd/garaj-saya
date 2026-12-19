package com.garajsaya.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class AuthException(message: String) : Exception(message)
class NotFoundException : Exception("not found")

/** The few Google Drive calls sync needs. Everything lives in the hidden per-app folder (appDataFolder). */
interface DriveApi {
    suspend fun email(token: String): String
    suspend fun find(token: String): String?
    suspend fun download(token: String, id: String): String
    /** Creates the file when [id] is null, else replaces its content. Returns the file id. */
    suspend fun upload(token: String, id: String?, body: String): String

    companion object {
        const val FILE = "garajsaya-sync.json"
        const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}

class HttpDrive(private val base: String = "https://www.googleapis.com") : DriveApi {
    private suspend fun call(token: String, method: String, path: String, body: String? = null, type: String? = null): String = withContext(Dispatchers.IO) {
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            // HttpURLConnection has no PATCH; Google APIs accept the override header.
            if (method == "PATCH") { c.requestMethod = "POST"; c.setRequestProperty("X-HTTP-Method-Override", "PATCH") } else c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type ?: "application/json; charset=UTF-8")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            when {
                code == 401 || code == 403 -> throw AuthException("Drive $code")
                code == 404 -> throw NotFoundException()
                code !in 200..299 -> throw java.io.IOException("Drive $code")
            }
            c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally { c.disconnect() }
    }

    override suspend fun email(token: String) =
        JSONObject(call(token, "GET", "/drive/v3/about?fields=user(emailAddress)")).getJSONObject("user").getString("emailAddress")

    override suspend fun find(token: String): String? {
        val q = URLEncoder.encode("name='${DriveApi.FILE}'", "UTF-8")
        val files = JSONObject(call(token, "GET", "/drive/v3/files?spaces=appDataFolder&q=$q&fields=files(id)&pageSize=10")).optJSONArray("files")
        return if (files != null && files.length() > 0) files.getJSONObject(0).getString("id") else null
    }

    override suspend fun download(token: String, id: String) = call(token, "GET", "/drive/v3/files/$id?alt=media")

    override suspend fun upload(token: String, id: String?, body: String): String {
        if (id != null) { call(token, "PATCH", "/upload/drive/v3/files/$id?uploadType=media", body); return id }
        val b = "garajsaya${System.currentTimeMillis()}"
        val meta = JSONObject().put("name", DriveApi.FILE).put("parents", org.json.JSONArray().put("appDataFolder"))
        val multi = "--$b\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n--$b\r\nContent-Type: application/json\r\n\r\n$body\r\n--$b--"
        return JSONObject(call(token, "POST", "/upload/drive/v3/files?uploadType=multipart&fields=id", multi, "multipart/related; boundary=$b")).getString("id")
    }
}
