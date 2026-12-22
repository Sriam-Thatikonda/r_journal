package com.baverika.r_journal.assistant

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class SpeechAvailability {
    data object Available : SpeechAvailability()
    data class Unavailable(val reason: String) : SpeechAvailability()
}

interface SpeechEngine {
    val availability: SpeechAvailability
    val isListening: StateFlow<Boolean>
    val partialText: StateFlow<String>
    val error: StateFlow<String?>

    fun startListening(languageTag: String = "en-IN", onResult: (String) -> Unit)
    fun stopListening()
    fun destroy()
}

/**
 * Strictly offline SpeechRecognizer wrapper.
 * Uses [SpeechRecognizer.isOnDeviceRecognitionAvailable] and
 * [SpeechRecognizer.createOnDeviceSpeechRecognizer] (API 31+).
 * Never falls back to an online recognition service.
 */
class OnDeviceSystemSpeechEngine(
    private val context: Context
) : SpeechEngine {

    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    override val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    override val error: StateFlow<String?> = _error.asStateFlow()

    override val availability: SpeechAvailability = checkOnDeviceAvailability(context)

    override fun startListening(languageTag: String, onResult: (String) -> Unit) {
        if (availability is SpeechAvailability.Unavailable) {
            _error.value = availability.reason
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            _error.value = "On-device speech recognition requires Android 12 or higher."
            return
        }

        _error.value = null
        _partialText.value = ""

        try {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            recognizer = sr

            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(errorCode: Int) {
                    _isListening.value = false
                    _error.value = when (errorCode) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again or type your command."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
                        else -> "On-device speech error (code $errorCode). You can type your command instead."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onResult(text)
                    } else {
                        _error.value = "No speech recognized. Try again or type your command."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    _partialText.value = matches?.firstOrNull().orEmpty()
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            sr.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _error.value = e.message ?: "Failed to start on-device speech recognizer."
        }
    }

    override fun stopListening() {
        _isListening.value = false
        recognizer?.stopListening()
    }

    override fun destroy() {
        _isListening.value = false
        recognizer?.destroy()
        recognizer = null
    }

    companion object {
        fun checkOnDeviceAvailability(context: Context): SpeechAvailability {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                return SpeechAvailability.Unavailable(
                    "On-device offline speech recognition requires Android 12+. Text input is always available."
                )
            }
            return if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                SpeechAvailability.Available
            } else {
                SpeechAvailability.Unavailable(
                    "On-device offline speech recognition is not available on this device. Text input is always available."
                )
            }
        }
    }
}
