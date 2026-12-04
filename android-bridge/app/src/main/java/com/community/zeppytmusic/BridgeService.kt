package com.community.zeppytmusic

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class BridgeService : Service() {

    companion object {
        const val PORT = 8080
        private const val CHANNEL_ID = "zepp_ytm_bridge_channel"
        private const val NOTIF_ID = 2001
        private const val YT_MUSIC_PKG = "com.google.android.apps.youtube.music"

        @Volatile
        var isRunning: Boolean = false

        @Volatile
        var lastEvent: String = "Aguardando comando do relogio..."
    }

    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        if (!isRunning) {
            isRunning = true
            startHttpServer()
        }
        return START_STICKY
    }

    private fun startForegroundSafe() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "TunePulse Bridge",
            NotificationManager.IMPORTANCE_LOW
        )
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text, PORT))
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            startForeground(NOTIF_ID, notif, serviceType)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun startHttpServer() {
        executor.execute {
            try {
                serverSocket?.close()
                val ss = ServerSocket().apply {
                    reuseAddress = true
                    bind(java.net.InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT), 32)
                }
                serverSocket = ss
                lastEvent = "Servidor ativo em 127.0.0.1:$PORT"
                while (isRunning && !ss.isClosed) {
                    val client = ss.accept()
                    client.tcpNoDelay = true
                    executor.execute { handleClient(client) }
                }
            } catch (e: Exception) {
                if (isRunning) {
                    lastEvent = "Erro servidor: ${e.message}"
                }
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            try {
                s.soTimeout = 18000
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val reqLine = reader.readLine() ?: return
                while (true) {
                    val hdr = reader.readLine()
                    if (hdr.isNullOrEmpty()) break
                }
                val parts = reqLine.split(" ")
                val path = if (parts.size >= 2) parts[1] else "/"
                val params = parseQuery(path)
                val cookie = AuthStore.getCookie(this)

                val respJson: JSONObject = try {
                    when {
                        params.containsKey("playlists") -> {
                            lastEvent = "Buscando playlists..."
                            InnertubeClient.getPlaylists(cookie)
                        }
                        params.containsKey("tracks") -> {
                            val pid = params["tracks"].orEmpty()
                            lastEvent = "Buscando faixas ($pid)..."
                            InnertubeClient.getTracks(cookie, pid)
                        }
                        params.containsKey("recommended") -> {
                            lastEvent = "Buscando recomendacoes..."
                            InnertubeClient.getRecommended(cookie)
                        }
                        params.containsKey("search") -> {
                            val q = params["search"].orEmpty()
                            lastEvent = "Busca: $q"
                            InnertubeClient.searchSongs(cookie, q)
                        }
                        params.containsKey("state") -> {
                            MediaNotificationListener.getPlaybackState(this)
                        }
                        params.containsKey("queue") -> {
                            MediaNotificationListener.getQueue(this)
                        }
                        params.containsKey("voice") -> {
                            lastEvent = "Ouvindo voz..."
                            val (text, err) = captureVoice()
                            lastEvent = if (text.isNotEmpty()) "Voz: $text" else "Voz: ${err ?: "vazio"}"
                            JSONObject().put("text", text).apply {
                                if (err != null) put("error", err)
                            }
                        }
                        params.containsKey("cmd") -> {
                            val cmd = params["cmd"].orEmpty()
                            val arg = params["arg"].orEmpty()
                            val res = MediaNotificationListener.dispatchCommand(this, cmd, arg)
                            lastEvent = "Cmd: $cmd ($res)"
                            JSONObject()
                                .put("ok", true)
                                .put("target", res)
                                .put("vol", MediaNotificationListener.getVolumePercent(this))
                        }
                        params.containsKey("id") -> {
                            val vid = params["id"].orEmpty()
                            val lid = params["list"].orEmpty()
                            val url = if (lid.isNotEmpty()) {
                                "https://music.youtube.com/watch?v=$vid&list=$lid"
                            } else {
                                "https://music.youtube.com/watch?v=$vid"
                            }
                            openYouTubeMusic(url)
                            lastEvent = "Faixa: $vid"
                            JSONObject().put("ok", true)
                        }
                        params.containsKey("list") -> {
                            val lid = params["list"].orEmpty()
                            openYouTubeMusic("https://music.youtube.com/playlist?list=$lid")
                            lastEvent = "Playlist: $lid"
                            JSONObject().put("ok", true)
                        }
                        else -> JSONObject().put("ok", true).put("status", "running")
                    }
                } catch (e: Exception) {
                    lastEvent = "Erro: ${e.message}"
                    JSONObject().put("error", e.message ?: "Erro interno")
                }

                val body = respJson.toString().toByteArray(Charsets.UTF_8)
                val header = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json; charset=utf-8\r\n" +
                    "Content-Length: ${body.size}\r\n" +
                    "Connection: close\r\n\r\n"
                val out = s.getOutputStream()
                out.write(header.toByteArray(Charsets.UTF_8))
                out.write(body)
                out.flush()
            } catch (_: Exception) {
            }
        }
    }

    private fun openYouTubeMusic(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage(YT_MUSIC_PKG)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(fallback)
        }
    }

    private fun captureVoice(): Pair<String, String?> {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return Pair("", "Sem permissao de microfone")

        val latch = CountDownLatch(1)
        var resultText = ""
        var lastPartial = ""
        var errMsg: String? = null
        var recognizer: SpeechRecognizer? = null

        mainHandler.post {
            try {
                if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                    errMsg = "Reconhecimento de voz indisponivel"
                    latch.countDown()
                    return@post
                }
                val sr = SpeechRecognizer.createSpeechRecognizer(this)
                recognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {
                        val p = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (p.isNotBlank()) lastPartial = p
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                    override fun onError(error: Int) {
                        if (lastPartial.isNotBlank()) {
                            resultText = lastPartial
                        } else {
                            errMsg = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH -> "Nao entendi (fale mais perto)"
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Nenhuma fala detectada"
                                SpeechRecognizer.ERROR_AUDIO -> "Erro de audio/mic"
                                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem internet para voz"
                                else -> "Erro voz ($error)"
                            }
                        }
                        latch.countDown()
                    }
                    override fun onResults(results: Bundle?) {
                        val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        resultText = list?.firstOrNull().orEmpty().ifBlank { lastPartial }
                        latch.countDown()
                    }
                })
                val lang = Locale.getDefault().toLanguageTag().ifBlank { "pt-BR" }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3000L)
                }
                sr.startListening(intent)
            } catch (e: Exception) {
                errMsg = e.message ?: "Erro mic"
                latch.countDown()
            }
        }

        val completed = latch.await(14, TimeUnit.SECONDS)
        mainHandler.post {
            try {
                recognizer?.stopListening()
                recognizer?.destroy()
            } catch (_: Exception) {}
        }
        if (!completed && resultText.isEmpty() && errMsg == null) {
            errMsg = "Tempo esgotado na voz"
        }
        return Pair(resultText, errMsg)
    }

    private fun parseQuery(path: String): Map<String, String> {
        val idx = path.indexOf('?')
        if (idx < 0 || idx + 1 >= path.length) return emptyMap()
        val map = mutableMapOf<String, String>()
        val pairs = path.substring(idx + 1).split("&")
        for (p in pairs) {
            val eq = p.indexOf('=')
            if (eq > 0) {
                val k = URLDecoder.decode(p.substring(0, eq), "UTF-8")
                val v = URLDecoder.decode(p.substring(eq + 1), "UTF-8")
                map[k] = v
            } else if (p.isNotEmpty()) {
                map[URLDecoder.decode(p, "UTF-8")] = ""
            }
        }
        return map
    }

    override fun onDestroy() {
        isRunning = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        executor.shutdownNow()
        super.onDestroy()
    }
}
