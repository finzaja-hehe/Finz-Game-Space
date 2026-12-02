package com.finz.gamespace

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.Toast

data class Track(val title: String, val res: String)

enum class PlayState { IDLE, LOADING, PLAYING, PAUSED }

object MusicPlayer {

    val tracks: List<Track> = listOf(
        Track("Sesuatu Di Jogja", "sesuatu_di_jogja"),
        Track("Sesi Potret", "sesi_potret"),
        Track("I'm Lady", "i_m_lady"),
        Track("Rock My Body", "rock_my_body"),
        Track("Duka - Last Child", "duka_last_child")
    )

    var index: Int = 0
        private set
    var state: PlayState = PlayState.IDLE
        private set
    var autoNext: Boolean = true
        private set
    var autoRepeat: Boolean = false
        private set

    var onChange: (() -> Unit)? = null

    private var mp: MediaPlayer? = null
    private var prefs: SharedPreferences? = null
    private var inited = false

    fun init(ctx: Context) {
        if (inited) return
        inited = true
        val p = ctx.applicationContext.getSharedPreferences("gs", Context.MODE_PRIVATE)
        prefs = p
        autoNext = p.getBoolean("music_auto", true)
        autoRepeat = p.getBoolean("music_repeat", false)
        index = p.getInt("music_last", 0).coerceIn(0, tracks.size - 1)
    }

    fun play(ctx: Context, i: Int) {
        val app = ctx.applicationContext
        init(app)
        index = i.coerceIn(0, tracks.size - 1)
        prefs?.edit()?.putInt("music_last", index)?.apply()
        releasePlayer()

        val resId = app.resources.getIdentifier(tracks[index].res, "raw", app.packageName)
        if (resId == 0) {
            state = PlayState.IDLE
            Toast.makeText(app, "File " + tracks[index].res + ".mp3 belum ada di res/raw", Toast.LENGTH_LONG).show()
            notifyChange()
            return
        }

        val p = MediaPlayer()
        mp = p
        state = PlayState.LOADING
        notifyChange()
        try {
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val afd = app.resources.openRawResourceFd(resId)
            try {
                p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            } finally {
                afd.close()
            }
            p.setOnPreparedListener { player ->
                if (mp === p) {
                    player.start()
                    state = PlayState.PLAYING
                    notifyChange()
                }
            }
            p.setOnCompletionListener {
                if (mp === p) onCompleted(app)
            }
            p.setOnErrorListener { _, _, _ ->
                if (mp === p) failed(app)
                true
            }
            p.prepareAsync()
        } catch (e: Exception) {
            failed(app)
        }
    }

    fun togglePlay(ctx: Context) {
        when (state) {
            PlayState.PLAYING -> {
                try {
                    mp?.pause()
                    state = PlayState.PAUSED
                } catch (e: Exception) {
                    failed(ctx.applicationContext)
                    return
                }
            }
            PlayState.PAUSED -> {
                try {
                    mp?.start()
                    state = PlayState.PLAYING
                } catch (e: Exception) {
                    failed(ctx.applicationContext)
                    return
                }
            }
            PlayState.LOADING -> {
            }
            PlayState.IDLE -> {
                play(ctx, index)
                return
            }
        }
        notifyChange()
    }

    fun next(ctx: Context) {
        play(ctx, (index + 1) % tracks.size)
    }

    fun prev(ctx: Context) {
        if (position() > 3000) play(ctx, index)
        else play(ctx, (index - 1 + tracks.size) % tracks.size)
    }

    fun stop() {
        releasePlayer()
        state = PlayState.IDLE
        notifyChange()
    }

    fun seekTo(ms: Int) {
        if (state == PlayState.PLAYING || state == PlayState.PAUSED) {
            try {
                mp?.seekTo(ms)
            } catch (e: Exception) {
            }
        }
    }

    fun position(): Int {
        if (state != PlayState.PLAYING && state != PlayState.PAUSED) return 0
        return try {
            mp?.currentPosition ?: 0
        } catch (e: Exception) {
            0
        }
    }

    fun duration(): Int {
        if (state != PlayState.PLAYING && state != PlayState.PAUSED) return 0
        return try {
            val d = mp?.duration ?: 0
            if (d > 0) d else 0
        } catch (e: Exception) {
            0
        }
    }

    fun toggleAutoNext() {
        autoNext = !autoNext
        prefs?.edit()?.putBoolean("music_auto", autoNext)?.apply()
        notifyChange()
    }

    fun toggleAutoRepeat() {
        autoRepeat = !autoRepeat
        prefs?.edit()?.putBoolean("music_repeat", autoRepeat)?.apply()
        notifyChange()
    }

    private fun onCompleted(app: Context) {
        val last = index >= tracks.size - 1
        when {
            autoNext && !last -> play(app, index + 1)
            autoNext && last && autoRepeat -> play(app, 0)
            !autoNext && autoRepeat -> play(app, index)
            else -> {
                releasePlayer()
                state = PlayState.IDLE
                notifyChange()
            }
        }
    }

    private fun failed(app: Context) {
        releasePlayer()
        state = PlayState.IDLE
        Toast.makeText(app, "Gagal memutar lagu", Toast.LENGTH_SHORT).show()
        notifyChange()
    }

    private fun releasePlayer() {
        val p = mp
        mp = null
        if (p != null) {
            try {
                p.setOnPreparedListener(null)
                p.setOnCompletionListener(null)
                p.setOnErrorListener(null)
                p.release()
            } catch (e: Exception) {
            }
        }
    }

    private fun notifyChange() {
        onChange?.invoke()
    }
}
