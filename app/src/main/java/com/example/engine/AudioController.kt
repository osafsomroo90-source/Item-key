package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R

class AudioController(private val context: Context) {

    private var soundPool: SoundPool? = null
    private var mediaPlayer: MediaPlayer? = null

    private var correctId = 0
    private var wrongId = 0
    private var coinId = 0
    private var victoryId = 0
    private var tapId = 0

    @Volatile private var soundEnabled = true
    @Volatile private var musicEnabled = true
    @Volatile private var musicVolume = 0.55f
    @Volatile private var sfxVolume = 0.85f
    @Volatile private var isForeground = true

    fun init() {
        if (soundPool != null) return
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            soundPool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build()
                .also { sp ->
                    correctId = sp.load(context, R.raw.sfx_correct, 1)
                    wrongId = sp.load(context, R.raw.sfx_wrong, 1)
                    coinId = sp.load(context, R.raw.sfx_coin, 1)
                    victoryId = sp.load(context, R.raw.sfx_victory, 1)
                    tapId = sp.load(context, R.raw.sfx_tap, 1)
                }
        }
    }

    fun updateSettings(
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        musicVolume: Float,
        sfxVolume: Float
    ) {
        this.soundEnabled = soundEnabled
        this.musicEnabled = musicEnabled
        this.musicVolume = musicVolume.coerceIn(0f, 1f)
        this.sfxVolume = sfxVolume.coerceIn(0f, 1f)

        if (musicEnabled && isForeground) {
            ensureMusicPlaying()
            mediaPlayer?.setVolume(this.musicVolume, this.musicVolume)
        } else {
            pauseMusic()
        }
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForeground = foreground
        if (foreground && musicEnabled) {
            ensureMusicPlaying()
        } else {
            pauseMusic()
        }
    }

    private fun ensureMusicPlaying() {
        runCatching {
            if (mediaPlayer == null) {
                mediaPlayer = MediaPlayer.create(context, R.raw.ambient_music)?.apply {
                    isLooping = true
                    setVolume(musicVolume, musicVolume)
                }
            }
            mediaPlayer?.let { mp ->
                if (!mp.isPlaying) {
                    mp.setVolume(musicVolume, musicVolume)
                    mp.start()
                }
            }
        }
    }

    private fun pauseMusic() {
        runCatching {
            mediaPlayer?.let { if (it.isPlaying) it.pause() }
        }
    }

    fun playCorrect() = playSfx(correctId)
    fun playWrong() = playSfx(wrongId)
    fun playCoin() = playSfx(coinId)
    fun playVictory() = playSfx(victoryId)
    fun playTap() = playSfx(tapId, volumeScale = 0.6f)

    private fun playSfx(sampleId: Int, volumeScale: Float = 1f) {
        if (!soundEnabled || sampleId == 0) return
        val v = (sfxVolume * volumeScale).coerceIn(0f, 1f)
        runCatching {
            soundPool?.play(sampleId, v, v, 1, 0, 1.0f)
        }
    }

    fun release() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
            soundPool?.release()
            soundPool = null
        }
    }
}
