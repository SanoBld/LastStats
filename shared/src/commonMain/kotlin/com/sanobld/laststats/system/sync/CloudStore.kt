package com.sanobld.laststats.system.sync

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Why the cloud could not be used. */
enum class SyncError { Network, Auth, Quota, Server, Password, Config }

class SyncException(val kind: SyncError, message: String = kind.name) : Exception(message)

/** A flat folder of files somewhere online. */
interface CloudStore {
    /** Every file of the folder: name to a revision that changes with its content. */
    suspend fun list(): Map<String, String>
    suspend fun read(name: String): ByteArray?
    /** Creates or replaces. Returns the new revision. */
    suspend fun write(name: String, bytes: ByteArray): String
    suspend fun delete(name: String)
}

internal val syncHttp: HttpClient by lazy {
    HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = 180_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 60_000
        }
    }
}

private fun fail(status: Int): Nothing = throw SyncException(
    when (status) {
        401, 403 -> SyncError.Auth
        413, 507 -> SyncError.Quota
        else -> SyncError.Server
    },
    "HTTP $status",
)

/** Google Drive, in the hidden folder of the app: it never sees the person's own files. */
class DriveStore(private val token: suspend () -> String) : CloudStore {
    private val api = "https://www.googleapis.com/drive/v3/files"
    private val upload = "https://www.googleapis.com/upload/drive/v3/files"
    private val ids = HashMap<String, String>()
    private val folderType = "application/vnd.google-apps.folder"
    private var folder = ""

    /** The "LastStats" folder of the person's Drive, made the first time. It only keeps the Drive tidy. */
    private suspend fun folderId(): String {
        if (folder.isNotEmpty()) return folder
        val q = "name='LastStats' and mimeType='$folderType' and trashed=false".encodeURLParameter()
        val r = call("$api?q=$q&orderBy=createdTime&fields=files(id)")
        if (r.status.value != 200) fail(r.status.value)
        val found = (Json.parseToJsonElement(r.bodyAsText()) as? JsonObject)?.get("files") as? JsonArray
        folder = (found?.firstOrNull() as? JsonObject)?.text("id").orEmpty()
        if (folder.isEmpty()) {
            val meta = JsonObject(mapOf("name" to JsonPrimitive("LastStats"), "mimeType" to JsonPrimitive(folderType)))
            val made = call(api, HttpMethod.Post, meta.toString().encodeToByteArray(), "application/json")
            if (made.status.value != 200) fail(made.status.value)
            folder = (Json.parseToJsonElement(made.bodyAsText()) as JsonObject).text("id")
        }
        return folder
    }

    private suspend fun call(url: String, method: HttpMethod = HttpMethod.Get, body: ByteArray? = null, type: String? = null) =
        syncHttp.request(url) {
            this.method = method
            header(HttpHeaders.Authorization, "Bearer ${token()}")
            if (body != null) setBody(ByteArrayContent(body, ContentType.parse(type ?: "application/octet-stream")))
        }

    override suspend fun list(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        ids.clear()
        var page = ""
        do {
            val r = call(
                // The app only sees the files it made: every one of them is a sync file, wherever it was moved
                "$api?q=${"trashed=false and mimeType!='$folderType'".encodeURLParameter()}" +
                    "&pageSize=1000&orderBy=modifiedTime%20desc&fields=nextPageToken,files(id,name,md5Checksum)" +
                    if (page.isEmpty()) "" else "&pageToken=$page",
            )
            if (r.status.value != 200) fail(r.status.value)
            val root = Json.parseToJsonElement(r.bodyAsText()) as? JsonObject ?: fail(500)
            for (f in (root["files"] as? JsonArray).orEmpty()) {
                val o = f as? JsonObject ?: continue
                val name = o.text("name")
                val id = o.text("id")
                // Two devices can create the same name at once: the newest is kept, the merge repairs the rest
                if (name in out) call("$api/$id", HttpMethod.Delete) else {
                    out[name] = o.text("md5Checksum")
                    ids[name] = id
                }
            }
            page = root.text("nextPageToken")
        } while (page.isNotEmpty())
        return out
    }

    override suspend fun read(name: String): ByteArray? {
        val id = ids[name] ?: return null
        val r = call("$api/${id.encodeURLParameter()}?alt=media")
        if (r.status.value == 404) return null
        if (r.status.value != 200) fail(r.status.value)
        return r.bodyAsBytes()
    }

    override suspend fun write(name: String, bytes: ByteArray): String {
        var id = ids[name]
        if (id == null) {
            val meta = JsonObject(mapOf("name" to JsonPrimitive(name), "parents" to JsonArray(listOf(JsonPrimitive(folderId())))))
            val r = call(api, HttpMethod.Post, meta.toString().encodeToByteArray(), "application/json")
            if (r.status.value != 200) fail(r.status.value)
            id = (Json.parseToJsonElement(r.bodyAsText()) as JsonObject).text("id")
            ids[name] = id
        }
        val r = call("$upload/$id?uploadType=media&fields=md5Checksum", HttpMethod.Patch, bytes)
        if (r.status.value != 200) fail(r.status.value)
        return (Json.parseToJsonElement(r.bodyAsText()) as JsonObject).text("md5Checksum")
    }

    override suspend fun delete(name: String) {
        val id = ids.remove(name) ?: return
        val r = call("$api/$id", HttpMethod.Delete)
        if (r.status.value !in listOf(200, 204, 404)) fail(r.status.value)
    }
}

private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

/** A WebDAV folder: Nextcloud, kDrive, Koofr, a NAS, or any personal server. */
@OptIn(ExperimentalEncodingApi::class)
class WebDavStore(url: String, user: String, password: String) : CloudStore {
    private val base = url.trim().trimEnd('/') + "/LastStats/"
    private val auth = "Basic " + Base64.encode("$user:$password".encodeToByteArray())

    private suspend fun call(url: String, method: HttpMethod, body: ByteArray? = null, depth: String? = null) =
        syncHttp.request(url) {
            this.method = method
            header(HttpHeaders.Authorization, auth)
            if (depth != null) header("Depth", depth)
            if (body != null) setBody(ByteArrayContent(body, ContentType.Application.OctetStream))
        }

    override suspend fun list(): Map<String, String> {
        var r = call(base, HttpMethod("PROPFIND"), depth = "1")
        if (r.status.value == 404) {
            val made = call(base, HttpMethod("MKCOL"))
            if (made.status.value !in listOf(201, 405)) fail(made.status.value)
            r = call(base, HttpMethod("PROPFIND"), depth = "1")
        }
        if (r.status.value != 207) fail(r.status.value)
        return parsePropfind(r.bodyAsText())
    }

    override suspend fun read(name: String): ByteArray? {
        val r = call(base + name.encodeURLParameter(), HttpMethod.Get)
        if (r.status.value == 404) return null
        if (r.status.value != 200) fail(r.status.value)
        return r.bodyAsBytes()
    }

    override suspend fun write(name: String, bytes: ByteArray): String {
        val r = call(base + name.encodeURLParameter(), HttpMethod.Put, bytes)
        if (r.status.value !in 200..204) fail(r.status.value)
        // Not every server sends the new tag: without one the file is read again at the next pass
        return r.headers[HttpHeaders.ETag]?.trim('"').orEmpty()
    }

    override suspend fun delete(name: String) {
        val r = call(base + name.encodeURLParameter(), HttpMethod.Delete)
        if (r.status.value !in listOf(200, 204, 404)) fail(r.status.value)
    }

    companion object {
        private val response = Regex("<(?:[A-Za-z0-9]+:)?response[ >].*?</(?:[A-Za-z0-9]+:)?response>", RegexOption.DOT_MATCHES_ALL)

        private fun tag(block: String, name: String): String =
            Regex("<(?:[A-Za-z0-9]+:)?$name(?: [^>]*)?>([^<]*)<").find(block)?.groupValues?.get(1)?.trim().orEmpty()

        /** Files (not folders) of a PROPFIND answer: name to tag, date or size. */
        fun parsePropfind(xml: String): Map<String, String> {
            val out = LinkedHashMap<String, String>()
            for (m in response.findAll(xml)) {
                val block = m.value
                if (Regex("<(?:[A-Za-z0-9]+:)?collection").containsMatchIn(block)) continue
                val href = tag(block, "href").trimEnd('/')
                if (href.isEmpty()) continue
                val name = decode(href.substringAfterLast('/'))
                val rev = tag(block, "getetag").replace("&quot;", "").trim('"')
                out[name] = rev.ifEmpty { tag(block, "getlastmodified") + "/" + tag(block, "getcontentlength") }
            }
            return out
        }

        private fun decode(s: String): String {
            val bytes = ArrayList<Byte>()
            var i = 0
            while (i < s.length) {
                val hex = if (s[i] == '%' && i + 2 < s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
                if (hex != null) { bytes.add(hex.toByte()); i += 3 } else { bytes.addAll(s[i].toString().encodeToByteArray().toList()); i++ }
            }
            return bytes.toByteArray().decodeToString()
        }
    }
}
