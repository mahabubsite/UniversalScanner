package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface VoiceCommand {
    data object StartScanning : VoiceCommand
    data object StopScanning : VoiceCommand
    data object WhatIsThis : VoiceCommand
    data object ExplainObject : VoiceCommand
    data object TranslateText : VoiceCommand
    data object FindPrice : VoiceCommand
    data object SaveObject : VoiceCommand
    data object CompareProducts : VoiceCommand
    data class FreeQuery(val query: String) : VoiceCommand
}

class VoiceController(private val context: Context) {

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun startListening(
        languageCode: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(
                if (languageCode == "bn") "এই ডিভাইসে ভয়েস রিকগনিশন উপলব্ধ নয়।"
                else "Speech recognition is unavailable on this device."
            )
            return
        }
        stopSpeaking()
        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        val localeTag = if (languageCode == "bn") "bn-BD" else "en-US"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
                _partialTranscript.value = ""
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _partialTranscript.value = ""
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        if (languageCode == "bn") "কথা বোঝা যায়নি, আবার চেষ্টা করুন।"
                        else "Didn't catch that. Please try again."
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_NETWORK -> "Network error during voice recognition."
                    else -> "Voice recognition interrupted (code $error)."
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                _partialTranscript.value = ""
                if (transcript.isNotBlank()) {
                    onResult(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                _partialTranscript.value = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e("VoiceController", "Failed to start SpeechRecognizer", e)
            _isListening.value = false
            onError(e.localizedMessage ?: "Failed to start voice input")
        }
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _isListening.value = false
        _partialTranscript.value = ""
    }

    fun speak(text: String, languageCode: String) {
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return
        val locale = if (languageCode == "bn") Locale("bn", "BD") else Locale.US
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        _isSpeaking.value = true
        engine.speak(
            text.take(2500),
            TextToSpeech.QUEUE_FLUSH,
            null,
            UUID.randomUUID().toString()
        )
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }

    companion object {
        fun parseCommand(raw: String): VoiceCommand {
            val lower = raw.lowercase(Locale.ROOT).trim()
            return when {
                lower.contains("start scan") || lower.contains("স্ক্যান শুরু") || lower.contains("চালু কর") ->
                    VoiceCommand.StartScanning
                lower.contains("stop scan") || lower.contains("pause") || lower.contains("স্ক্যান বন্ধ") || lower.contains("থামাও") ->
                    VoiceCommand.StopScanning
                lower.contains("translate") || lower.contains("অনুবাদ") ->
                    VoiceCommand.TranslateText
                lower.contains("price") || lower.contains("cost") || lower.contains("দাম") || lower.contains("কত টাকা") ->
                    VoiceCommand.FindPrice
                lower.contains("save") || lower.contains("bookmark") || lower.contains("সংরক্ষণ") || lower.contains("সেভ") ->
                    VoiceCommand.SaveObject
                lower.contains("compare") || lower.contains("তুলনা") ->
                    VoiceCommand.CompareProducts
                lower.contains("explain") || lower.contains("বিস্তারিত") || lower.contains("ব্যাখ্যা") ->
                    VoiceCommand.ExplainObject
                lower.contains("what is this") || lower.contains("এটা কী") || lower.contains("এটি কী") ->
                    VoiceCommand.WhatIsThis
                else -> VoiceCommand.FreeQuery(raw)
            }
        }
    }
}
