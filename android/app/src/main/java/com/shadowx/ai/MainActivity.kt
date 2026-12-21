package com.shadowx.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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

    private val bgColor = Color.rgb(8, 10, 24)
    private val panelColor = Color.rgb(22, 25, 48)
    private val cyan = Color.rgb(0, 220, 255)
    private val white = Color.rgb(235, 240, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createDashboard()
        initializeTts()

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Speech recognition is not available"
            return
        }

        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer.setRecognitionListener(createRecognitionListener())
    }

    private fun createDashboard() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 32, 24, 28)
            setBackgroundColor(bgColor)
        }

        val title = TextView(this).apply {
            text = "SHADOW X"
            textSize = 32f
            setTextColor(cyan)
            gravity = Gravity.CENTER
            letterSpacing = 0.18f
        }

        val subtitle = TextView(this).apply {
            text = "HYBRID JARVIS  •  AI CORE"
            textSize = 12f
            setTextColor(white)
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
        }

        val heroPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 34, 18, 34)
            background = GradientDrawable().apply {
                setColor(panelColor)
                cornerRadius = 28f
                setStroke(2, Color.rgb(90, 65, 180))
            }
        }

        val core = TextView(this).apply {
            text = "◈"
            textSize = 82f
            setTextColor(cyan)
            gravity = Gravity.CENTER
        }

        val coreTitle = TextView(this).apply {
            text = "SHADOW CORE"
            textSize = 21f
            setTextColor(white)
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
        }

        val coreInfo = TextView(this).apply {
            text = "YOUR PERSONAL AI ASSISTANT"
            textSize = 11f
            setTextColor(cyan)
            gravity = Gravity.CENTER
        }

        heroPanel.addView(core)
        heroPanel.addView(coreTitle)
        heroPanel.addView(coreInfo)

        status = TextView(this).apply {
            text = "●  VOICE SERVICE OFF"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(8, 26, 8, 24)
        }

        val start = Button(this).apply {
            text = "START VOICE"
            textSize = 16f
            setTextColor(bgColor)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(cyan)
                cornerRadius = 18f
            }
            setOnClickListener { requestVoicePermissions() }
        }

        val stop = Button(this).apply {
            text = "STOP VOICE"
            textSize = 16f
            setTextColor(white)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.rgb(110, 35, 65))
                cornerRadius = 18f
            }
            setOnClickListener { stopVoice() }
        }

        fun buttonParams(): LinearLayout.LayoutParams {
            return LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                58
            ).apply {
                setMargins(0, 8, 0, 8)
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(
            heroPanel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                setMargins(0, 32, 0, 12)
            }
        )
        layout.addView(status)
        layout.addView(start, buttonParams())
        layout.addView(stop, buttonParams())

        setContentView(layout)
    }

    private fun initializeTts() {
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                val languageResult = tts?.setLanguage(Locale("bn", "BD"))

                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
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
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {

            override fun onReadyForSpeech(params: Bundle?) {
                status.text = "●  LISTENING..."
            }

            override fun onBeginningOfSpeech() {
                status.text = "HEARING YOUR VOICE..."
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                status.text = "PROCESSING YOUR VOICE..."
            }

            override fun onError(error: Int) {
                if (voiceActive) {
                    status.text = "LISTENING AGAIN..."
                    handler.postDelayed({ startListening() }, 1000)
                }
            }

            override fun onResults(results: Bundle?) {
                val spokenText = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    status.text = "YOU: $spokenText"
                    sendToGemini(spokenText)
                } else if (voiceActive) {
                    handler.postDelayed({ startListening() }, 700)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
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

        if (requestCode == 100 &&
            grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            startVoiceService()
        } else {
            status.text = "REQUIRED PERMISSION NOT GRANTED"
        }
    }

    private fun startVoiceService() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "SPEECH RECOGNITION UNAVAILABLE"
            return
        }

        if (!::recognizer.isInitialized) {
            status.text = "SPEECH RECOGNIZER NOT READY"
            return
        }

        val intent = Intent(this, VoiceService::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        voiceActive = true
        status.text = "STARTING VOICE..."
        startListening()
    }

    private fun startListening() {
        if (!voiceActive || !::recognizer.isInitialized) return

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
            status.text = "LISTENING ERROR: ${e.message}"
            handler.postDelayed({ startListening() }, 1500)
        }
    }

    private fun sendToGemini(spokenText: String) {
        status.text = "SHADOW X IS THINKING..."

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
                            status.text = "VOICE OUTPUT UNAVAILABLE"
                            handler.postDelayed({ startListening() }, 1500)
                        }
                    }
                }

            } catch (e: Exception) {
                runOnUiThread {
                    if (voiceActive) {
                        status.text = "CONNECTION ERROR: ${e.message}"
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

        tts?.stop()
        stopService(Intent(this, VoiceService::class.java))
        status.text = "●  VOICE SERVICE OFF"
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
