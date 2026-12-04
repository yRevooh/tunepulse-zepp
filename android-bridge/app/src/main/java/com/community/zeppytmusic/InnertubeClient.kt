package com.community.zeppytmusic

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

object InnertubeClient {
    private const val ORIGIN = "https://music.youtube.com"
    private const val CLIENT_NAME = "WEB_REMIX"
    private const val CLIENT_VERSION = "1.20241120.01.00"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private fun sha1Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun buildContext(): JSONObject {
        val loc = Locale.getDefault()
        val hl = loc.language.ifBlank { "en" }
        val gl = loc.country.ifBlank { "US" }
        return JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", CLIENT_NAME)
                .put("clientVersion", CLIENT_VERSION)
                .put("hl", hl)
                .put("gl", gl)
        )
    }

    private fun post(endpoint: String, bodyObj: JSONObject, cookie: String): JSONObject {
        bodyObj.put("context", buildContext())
        val url = URL("$ORIGIN/youtubei/v1/$endpoint?prettyPrint=false")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 12000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Origin", ORIGIN)
            setRequestProperty("Referer", "$ORIGIN/")
            setRequestProperty("X-Origin", ORIGIN)
            setRequestProperty("X-Goog-AuthUser", "0")
            if (cookie.isNotBlank()) {
                setRequestProperty("Cookie", cookie)
                val sapisid = AuthStore.extractSapisid(cookie)
                if (sapisid.isNotEmpty()) {
                    val ts = System.currentTimeMillis() / 1000L
                    val hash = sha1Hex("$ts $sapisid $ORIGIN")
                    setRequestProperty("Authorization", "SAPISIDHASH ${ts}_$hash")
                }
            }
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
            it.write(bodyObj.toString())
        }

        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        if (conn.responseCode !in 200..299) {
            throw RuntimeException("YT Music HTTP ${conn.responseCode}")
        }
        return JSONObject(text)
    }

    private fun extractFirstText(obj: Any?): String {
        when (obj) {
            is JSONObject -> {
                if (obj.has("runs")) {
                    val runs = obj.optJSONArray("runs")
                    if (runs != null && runs.length() > 0) {
                        val sb = StringBuilder()
                        for (i in 0 until runs.length()) {
                            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
                        }
                        val t = sb.toString().trim()
                        if (t.isNotEmpty()) return t
                    }
                }
                if (obj.has("simpleText")) {
                    val t = obj.optString("simpleText").trim()
                    if (t.isNotEmpty()) return t
                }
            }
        }
        return ""
    }

    private fun cleanTitle(raw: String): String {
        return raw.replace("\n", " ").trim().take(40)
    }

    private fun collectPlaylists(node: Any?, seen: MutableSet<String>, out: JSONArray) {
        if (out.length() >= 25 || node == null) return
        when (node) {
            is JSONObject -> {
                val twoRow = node.optJSONObject("musicTwoRowItemRenderer")
                if (twoRow != null) {
                    val browseId = twoRow.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("browseEndpoint")
                        ?.optString("browseId").orEmpty()
                    val title = extractFirstText(twoRow.optJSONObject("title"))
                    if (browseId.startsWith("VL") && title.isNotEmpty()) {
                        val pid = browseId.removePrefix("VL")
                        if (pid.isNotEmpty() && pid != "LM" && seen.add(pid)) {
                            out.put(JSONObject().put("id", pid).put("title", cleanTitle(title)))
                        }
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectPlaylists(node.opt(keys.next()), seen, out)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylists(node.opt(i), seen, out)
                }
            }
        }
    }

    private fun collectTracks(node: Any?, seen: MutableSet<String>, out: JSONArray, maxCount: Int) {
        if (out.length() >= maxCount || node == null) return
        when (node) {
            is JSONObject -> {
                val listItem = node.optJSONObject("musicResponsiveListItemRenderer")
                if (listItem != null) {
                    val vid = findVideoId(listItem)
                    val title = findItemTitle(listItem)
                    if (vid.isNotEmpty() && title.isNotEmpty() && seen.add(vid)) {
                        out.put(JSONObject().put("videoId", vid).put("title", cleanTitle(title)))
                    }
                }
                val twoRow = node.optJSONObject("musicTwoRowItemRenderer")
                if (twoRow != null) {
                    val vid = twoRow.optJSONObject("navigationEndpoint")
                        ?.optJSONObject("watchEndpoint")
                        ?.optString("videoId").orEmpty()
                    val title = extractFirstText(twoRow.optJSONObject("title"))
                    if (vid.isNotEmpty() && title.isNotEmpty() && seen.add(vid)) {
                        out.put(JSONObject().put("videoId", vid).put("title", cleanTitle(title)))
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectTracks(node.opt(keys.next()), seen, out, maxCount)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectTracks(node.opt(i), seen, out, maxCount)
                }
            }
        }
    }

    private fun findVideoId(item: JSONObject): String {
        val pd = item.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
        if (pd.isNotEmpty()) return pd
        val overlay = item.optJSONObject("overlay")
            ?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("musicPlayButtonRenderer")
            ?.optJSONObject("playNavigationEndpoint")
            ?.optJSONObject("watchEndpoint")
            ?.optString("videoId").orEmpty()
        if (overlay.isNotEmpty()) return overlay
        val cols = item.optJSONArray("flexColumns") ?: return ""
        for (i in 0 until cols.length()) {
            val runs = cols.optJSONObject(i)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
                ?.optJSONArray("runs") ?: continue
            for (j in 0 until runs.length()) {
                val v = runs.optJSONObject(j)
                    ?.optJSONObject("navigationEndpoint")
                    ?.optJSONObject("watchEndpoint")
                    ?.optString("videoId").orEmpty()
                if (v.isNotEmpty()) return v
            }
        }
        return ""
    }

    private fun findItemTitle(item: JSONObject): String {
        val cols = item.optJSONArray("flexColumns") ?: return ""
        if (cols.length() > 0) {
            val txt = cols.optJSONObject(0)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")
            val t = extractFirstText(txt)
            if (t.isNotEmpty()) return t
        }
        return ""
    }

    fun getPlaylists(cookie: String): JSONObject {
        val out = JSONArray()
        val seen = mutableSetOf<String>()
        if (AuthStore.extractSapisid(cookie).isEmpty()) {
            return JSONObject().put("error", "Faca login no app Zepp YT Bridge")
        }
        out.put(JSONObject().put("id", "LM").put("title", "Musicas Curtidas"))
        seen.add("LM")
        val json = post("browse", JSONObject().put("browseId", "FEmusic_liked_playlists"), cookie)
        collectPlaylists(json, seen, out)
        return JSONObject().put("result", out)
    }

    fun getTracks(cookie: String, playlistId: String): JSONObject {
        if (playlistId.isBlank()) return JSONObject().put("result", JSONArray())
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        val json = post("browse", JSONObject().put("browseId", browseId), cookie)
        val out = JSONArray()
        collectTracks(json, mutableSetOf(), out, 25)
        return JSONObject().put("result", out)
    }

    fun getRecommended(cookie: String): JSONObject {
        val json = post("browse", JSONObject().put("browseId", "FEmusic_home"), cookie)
        val out = JSONArray()
        collectTracks(json, mutableSetOf(), out, 20)
        return JSONObject().put("result", out)
    }

    fun searchSongs(cookie: String, query: String): JSONObject {
        val body = JSONObject()
            .put("query", query)
            .put("params", "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
        val json = post("search", body, cookie)
        val out = JSONArray()
        collectTracks(json, mutableSetOf(), out, 15)
        if (out.length() == 0) {
            val fallback = post("search", JSONObject().put("query", query), cookie)
            collectTracks(fallback, mutableSetOf(), out, 15)
        }
        return JSONObject().put("result", out).put("query", query)
    }
}
