package com.nova.asistente.core

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.nova.asistente.data.VexiaPrefs

/**
 * Motor de voz de Vexia: **NO usa el TextToSpeech nativo de Android**.
 *
 * El motor de voz de Android del sistema está deshabilitado por diseño: Vexia solo
 * habla con su voz humana femenina neuronal (NeuralVoiceEngine). Esta clase se mantiene
 * únicamente para reproducir los clips de voz pregrabados (assets/voice - .mp3), que son
 * voz humana, y para exponer una interfaz compatible con el resto de la app.
 */
class TtsEngine(context: Context) {
    interface Listener {
        fun onReady(engineName: String, voiceCount: Int)
        fun onSpeechStart(text: String)
        fun onSpeechEnd()
    }

    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var listener: Listener? = null
    private var clipPlayer: MediaPlayer? = null
    private var gen = 0

    fun setListener(l: Listener?) { listener = l }

    fun isReady(): Boolean = false

    /** El motor nativo de Android nunca se inicializa. */
    fun engineLabel(): String = "Voz humana neuronal (TTS sistema deshabilitado)"

    fun availableVoices(): List<com.nova.asistente.data.VoiceOption> = emptyList()

    /**
     * Hablar con el TTS de Android está deshabilitado: no se genera voz del sistema.
     * Se invoca el callback de finalización de inmediato para que la app no se bloquee.
     */
    fun speak(text: String, emotion: String = "warm", onDone: (() -> Unit)? = null) {
        onDone?.invoke()
    }

    /** Reproduce un clip de voz pregrabado de Vexia (assets/voice/<name>.mp3). */
    fun playCue(name: String, onDone: (() -> Unit)? = null) {
        if (!VexiaPrefs.uiSounds(ctx)) {
            onDone?.invoke()
            return
        }
        stopClip()
        try {
            val afd = ctx.assets.openFd("voice/$name.mp3")
            val mp = MediaPlayer()
            clipPlayer = mp
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.prepare()
            mp.setOnCompletionListener {
                stopClip()
                onDone?.invoke()
            }
            mp.setOnErrorListener { _, _, _ ->
                stopClip()
                onDone?.invoke()
                true
            }
            mp.start()
        } catch (_: Throwable) {
            onDone?.invoke()
        }
    }

    private fun stopClip() {
        runCatching {
            clipPlayer?.stop()
            clipPlayer?.release()
        }
        clipPlayer = null
    }

    fun isSpeaking(): Boolean = clipPlayer != null

    fun stop() {
        gen++
        stopClip()
        listener?.onSpeechEnd()
    }

    fun shutdown() {
        stop()
    }
}
