package com.shadowx.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var recognizer: SpeechRecognizer
    private var tts: TextToSpeech? = null
    private var voiceActive = false
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
        }

        val title = TextView(this).apply {
            text = "SHADOW X AI"
            textSize = 28f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "Voice service is OFF"
            textSize = 16f
            gravity = Gravity.CENTER
        }

        val start = Button(this).apply {
            text = "START VOICE"
            setOnClickListener { requestVoicePermissions() }
        }

        val stop = Button(this).apply {
            text = "STOP VOICE"
            setOnClickListener { stopVoice() }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(start)
        layout.addView(stop)
        setContentView(layout)

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val languageResult = tts?.setLanguage(Locale("bn", "BD"))
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.language = Locale.ENGLISH
                }

                tts?.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}

                        override fun onDone(utteranceId: String?) {
                            handler.post {
                                if (voiceActive) startListening()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            handler.post {
                                if (voiceActive) startListening()
                            }
                        }
                    }
                )
            }
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Speech recognition is not available on this phone"
            return
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                status.text = "Listening..."
            }

            override fun onBeginningOfSpeech() {
                status.text = "Hearing your voice..."
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                status.text = "Processing your voice..."
            }

            override fun onError(error: Int) {
                if (voiceActive) {
                    status.text = "Listening again..."
                    handler.postDelayed({ startListening() }, 900)
                }
            }

            override fun onResults(results: Bundle?) {
                val spokenText = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    status.text = "You: $spokenText"
                    sendToGemini(spokenText)
                } else if (voiceActive) {
                    handler.postDelayed({ startListening() }, 700)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun requestVoicePermissions() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)

        if (Build.VERSION.SDK_INT >= 33) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 100)
        } else {
            startVoiceService()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 100 && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startVoiceService()
        } else {
            status.text = "Required permissions were not granted"
        }
    }

    private fun startVoiceService() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Speech recognition is unavailable"
            return
        }

        val intent = Intent(this, VoiceService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        voiceActive = true
        status.text = "Starting voice..."
        startListening()
    }

    private fun startListening() {
        if (!voiceActive) return

        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            recognizer.startListening(intent)
        } catch (e: Exception) {
            status.text = "Could not start listening: ${e.message}"
            handler.postDelayed({ startListening() }, 1500)
        }
    }

    private fun sendToGemini(spokenText: String) {
        status.text = "SHADOW X is thinking..."

        Thread {
            var connection: HttpURLConnection? = null

            try {
                connection = (URL("http://127.0.0.1:3000/api/chat")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }

                val messages = JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", spokenText)
                )

                val requestBody = JSONObject()
                    .put("messages", messages)
                    .toString()

                connection.outputStream.use {
                    it.write(requestBody.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode
                val responseStream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val responseText = responseStream.bufferedReader().use {
                    it.readText()
                }

                if (responseCode !in 200..299) {
                    throw Exception("Server HTTP $responseCode")
                }

                val reply = JSONObject(responseText).optString("reply")

                if (reply.isBlank()) {
                    throw Exception("Empty AI response")
                }

                runOnUiThread {
                    if (voiceActive) {
                        status.text = "SHADOW X: $reply"

                        val speechResult = tts?.speak(
                            reply,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "shadow_reply"
                        )

                        if (speechResult == TextToSpeech.ERROR || tts == null) {
                            status.text = "Reply received, but voice output is unavailable"
                            handler.postDelayed({ startListening() }, 1500)
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (voiceActive) {
                        status.text = "Connection error: ${e.message}"
                        handler.postDelayed({ startListening() }, 2000)
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun stopVoice() {
        voiceActive = false
        handler.removeCallbacksAndMessages(null)

        if (::recognizer.isInitialized) {
            recognizer.cancel()
        }

        stopService(Intent(this, VoiceService::class.java))
        status.text = "Voice service is OFF"
    }

    override fun onDestroy() {
        stopVoice()

        if (::recognizer.isInitialized) {
            recognizer.destroy()
        }

        tts?.stop()
        tts?.shutdown()
        tts = null

        super.onDestroy()
    }
}
