package com.jt.notes.data

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import java.io.File
import java.util.Locale

/** Outcome of turning a recorded clip into text. */
sealed interface Transcript {
    data class Text(val text: String) : Transcript
    data class Failed(val reason: String) : Transcript
}

/**
 * Turns a recorded voice clip into text on the device, using Google's ML Kit
 * speech recognition (needs the AICore app and a one-time model download).
 * It is an alpha API, so every failure comes back as a plain message instead
 * of crashing the app.
 */
object Transcriber {
    suspend fun transcribe(file: File): Transcript {
        if (!file.exists()) return Transcript.Failed("The recording file is missing")
        return try {
            val recognizer = SpeechRecognition.getClient(
                speechRecognizerOptions { locale = Locale.getDefault() },
            )
            try {
                val status = recognizer.checkStatus()
                if (status == FeatureStatus.UNAVAILABLE) {
                    return Transcript.Failed("This phone does not support on-device transcription yet")
                }
                if (status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.DOWNLOADING) {
                    var failed = false
                    recognizer.download().collect { s ->
                        if (s is DownloadStatus.DownloadFailed) failed = true
                    }
                    if (failed) return Transcript.Failed("The speech model could not be downloaded")
                }
                val request = speechRecognizerRequest { audioSource = AudioSource.fromFile(file) }
                val out = StringBuilder()
                var error: String? = null
                recognizer.startRecognition(request).collect { r ->
                    when (r) {
                        is SpeechRecognizerResponse.FinalTextResponse -> {
                            if (out.isNotEmpty()) out.append(' ')
                            out.append(r.text.trim())
                        }
                        is SpeechRecognizerResponse.ErrorResponse -> error = "Transcription failed"
                        else -> {}
                    }
                }
                when {
                    out.isNotBlank() -> Transcript.Text(out.toString())
                    error != null -> Transcript.Failed(error!!)
                    else -> Transcript.Failed("No speech was found in the recording")
                }
            } finally {
                recognizer.close()
            }
        } catch (e: Exception) {
            Transcript.Failed("Transcription is not available right now")
        }
    }
}
