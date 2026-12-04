package com.community.zeppytmusic

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject

class MediaNotificationListener : NotificationListenerService() {

    companion object {
        private const val YT_MUSIC_PKG = "com.google.android.apps.youtube.music"
        private const val DEFAULT_ACCENT = 0xE60023
        private const val DEFAULT_BG = 0x161616

        private fun findController(context: Context): MediaController? {
            return try {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val comp = ComponentName(context, MediaNotificationListener::class.java)
                val controllers: List<MediaController> = msm.getActiveSessions(comp)
                controllers.firstOrNull { it.packageName == YT_MUSIC_PKG }
                    ?: controllers.firstOrNull()
            } catch (_: Exception) {
                null
            }
        }

        fun getVolumePercent(context: Context): Int {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            return (cur * 100) / max
        }

        private fun extractAlbumColors(bmp: Bitmap?): Pair<Int, Int> {
            if (bmp == null || bmp.width <= 0 || bmp.height <= 0) {
                return Pair(DEFAULT_ACCENT, DEFAULT_BG)
            }
            return try {
                val stepX = (bmp.width / 10).coerceAtLeast(1)
                val stepY = (bmp.height / 10).coerceAtLeast(1)
                var bestColor = DEFAULT_ACCENT
                var bestScore = -1f
                val hsv = FloatArray(3)
                var x = stepX / 2
                while (x < bmp.width) {
                    var y = stepY / 2
                    while (y < bmp.height) {
                        val px = bmp.getPixel(x, y)
                        Color.colorToHSV(px, hsv)
                        val sat = hsv[1]
                        val bri = hsv[2]
                        if (bri in 0.22f..0.95f && sat > 0.20f) {
                            val score = sat * 2.0f + bri
                            if (score > bestScore) {
                                bestScore = score
                                // Normalize brightness so accent is vibrant on AMOLED/LCD
                                val outHsv = floatArrayOf(hsv[0], sat.coerceIn(0.45f, 0.92f), bri.coerceIn(0.55f, 0.90f))
                                bestColor = Color.HSVToColor(outHsv) and 0xFFFFFF
                            }
                        }
                        y += stepY
                    }
                    x += stepX
                }
                val r = ((bestColor shr 16) and 0xFF)
                val g = ((bestColor shr 8) and 0xFF)
                val b = (bestColor and 0xFF)
                val bgR = (12 + r * 0.18f).toInt().coerceIn(12, 64)
                val bgG = (12 + g * 0.18f).toInt().coerceIn(12, 64)
                val bgB = (12 + b * 0.18f).toInt().coerceIn(12, 64)
                val bg = (bgR shl 16) or (bgG shl 8) or bgB
                Pair(bestColor, bg)
            } catch (_: Exception) {
                Pair(DEFAULT_ACCENT, DEFAULT_BG)
            }
        }

        fun getPlaybackState(context: Context): JSONObject {
            val obj = JSONObject()
            obj.put("vol", getVolumePercent(context))

            val ctrl = findController(context)
            if (ctrl == null) {
                obj.put("title", "YouTube Music")
                obj.put("artist", "Nada tocando")
                obj.put("playing", false)
                obj.put("pos", 0)
                obj.put("dur", 0)
                obj.put("accent", DEFAULT_ACCENT)
                obj.put("bg", DEFAULT_BG)
                obj.put("liked", false)
                return obj
            }

            val meta = ctrl.metadata
            val pb = ctrl.playbackState
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?: "YouTube Music"
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: ""
            val durMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)

            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            val (accent, bg) = extractAlbumColors(art)

            val state = pb?.state ?: PlaybackState.STATE_NONE
            val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            var posMs = (pb?.position ?: 0L).coerceAtLeast(0L)
            if (playing && pb != null && pb.lastPositionUpdateTime > 0L) {
                val delta = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
                if (delta > 0L) {
                    posMs += (delta * pb.playbackSpeed).toLong()
                }
            }
            if (durMs > 0L && posMs > durMs) posMs = durMs

            var liked = false
            try {
                val rating = meta?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
                if (rating != null && rating.hasHeart()) liked = true
                if (rating != null && rating.isThumbUp) liked = true
            } catch (_: Exception) {}

            obj.put("title", title.take(36))
            obj.put("artist", artist.take(28))
            obj.put("playing", playing)
            obj.put("pos", (posMs / 1000L).toInt())
            obj.put("dur", (durMs / 1000L).toInt())
            obj.put("accent", accent)
            obj.put("bg", bg)
            obj.put("liked", liked)
            return obj
        }

        fun getQueue(context: Context): JSONObject {
            val out = JSONArray()
            val ctrl = findController(context)
            val items = ctrl?.queue
            if (items != null) {
                for (i in 0 until items.size.coerceAtMost(20)) {
                    val q = items[i]
                    val t = q.description?.title?.toString()?.trim().orEmpty()
                    if (t.isNotEmpty()) {
                        out.put(JSONObject().put("qid", q.queueId).put("title", t.take(34)))
                    }
                }
            }
            return JSONObject().put("result", out)
        }

        private fun triggerCustomAction(ctrl: MediaController, keywords: List<String>): Boolean {
            val actions = ctrl.playbackState?.customActions ?: return false
            for (act in actions) {
                val id = (act.action ?: "").lowercase()
                val name = (act.name?.toString() ?: "").lowercase()
                if (keywords.any { k -> id.contains(k) || name.contains(k) }) {
                    ctrl.transportControls.sendCustomAction(act, act.extras)
                    return true
                }
            }
            return false
        }

        fun dispatchCommand(context: Context, cmd: String, arg: String = ""): String {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (cmd == "volup") {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                return "ok:vol=${getVolumePercent(context)}"
            }
            if (cmd == "voldown") {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                return "ok:vol=${getVolumePercent(context)}"
            }

            val target = findController(context)
            if (target != null) {
                val controls = target.transportControls
                val pb = target.playbackState
                when (cmd) {
                    "playpause" -> {
                        val state = pb?.state
                        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                            controls.pause()
                        } else {
                            controls.play()
                        }
                    }
                    "next" -> controls.skipToNext()
                    "prev" -> controls.skipToPrevious()
                    "seekfwd" -> {
                        val cur = (pb?.position ?: 0L).coerceAtLeast(0L)
                        controls.seekTo(cur + 15000L)
                    }
                    "seekback" -> {
                        val cur = (pb?.position ?: 0L).coerceAtLeast(0L)
                        controls.seekTo((cur - 15000L).coerceAtLeast(0L))
                    }
                    "seekto" -> {
                        val sec = arg.toLongOrNull() ?: 0L
                        controls.seekTo((sec * 1000L).coerceAtLeast(0L))
                    }
                    "like" -> {
                        if (!triggerCustomAction(target, listOf("thumb_up", "thumbs_up", "like", "gostei", "favorit"))) {
                            try { controls.setRating(Rating.newThumbRating(true)) } catch (_: Exception) {}
                        }
                    }
                    "dislike" -> {
                        if (!triggerCustomAction(target, listOf("thumb_down", "thumbs_down", "dislike"))) {
                            try { controls.setRating(Rating.newThumbRating(false)) } catch (_: Exception) {}
                        }
                    }
                    "shuffle" -> {
                        triggerCustomAction(target, listOf("shuffle", "aleat"))
                    }
                    "repeat" -> {
                        triggerCustomAction(target, listOf("repeat", "repet"))
                    }
                    "queueitem" -> {
                        val qid = arg.toLongOrNull()
                        if (qid != null) controls.skipToQueueItem(qid)
                    }
                    else -> return "cmd_unknown"
                }
                return "ok:${target.packageName}"
            }

            val keyCode = when (cmd) {
                "playpause" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                else -> return "cmd_unknown"
            }
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            return "ok:audiomanager"
        }
    }
}
