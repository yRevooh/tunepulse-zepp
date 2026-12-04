package com.community.zeppytmusic

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import org.json.JSONObject

class MediaNotificationListener : NotificationListenerService() {

    companion object {
        private const val YT_MUSIC_PKG = "com.google.android.apps.youtube.music"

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

            obj.put("title", title.take(36))
            obj.put("artist", artist.take(28))
            obj.put("playing", playing)
            obj.put("pos", (posMs / 1000L).toInt())
            obj.put("dur", (durMs / 1000L).toInt())
            return obj
        }

        fun dispatchCommand(context: Context, cmd: String): String {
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
                when (cmd) {
                    "playpause" -> {
                        val state = target.playbackState?.state
                        if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                            controls.pause()
                        } else {
                            controls.play()
                        }
                    }
                    "next" -> controls.skipToNext()
                    "prev" -> controls.skipToPrevious()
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
