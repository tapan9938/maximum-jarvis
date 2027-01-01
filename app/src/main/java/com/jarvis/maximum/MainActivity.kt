package com.jarvis.maximum

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.provider.AlarmClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    companion object {
        @Volatile
        var isVisible = false
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var status: TextView
    private lateinit var heard: TextView
    private lateinit var reply: TextView
    private lateinit var endpoint: EditText
    private val prefs by lazy { getSharedPreferences("jarvis", MODE_PRIVATE) }
    private val memory by lazy { JarvisMemory(this) }
    private val defaultEndpoint = "https://jarvis-cloud-rxry.onrender.com/api/chat"

    private lateinit var wakeButton: Button
    private var wakeActive = false
    private var wakeReceiverRegistered = false

    private val wakeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                JarvisWakeWordService.ACTION_WAKE -> {
                    wakeActive = true
                    if (::wakeButton.isInitialized) {
                        wakeButton.text = "STOP JARVIS LISTENING"
                    }
                    status.text = "JARVIS ACTIVATED - SPEAK COMMAND"
                }

                JarvisWakeWordService.ACTION_COMMAND -> {
                    val phrase = intent.getStringExtra(
                        JarvisWakeWordService.EXTRA_COMMAND
                    ).orEmpty().trim()

                    if (phrase.isNotBlank()) {
                        heard.text = "You said: $phrase"
                        handle(phrase)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()

        val wakeFilter = IntentFilter().apply {
            addAction(JarvisWakeWordService.ACTION_WAKE)
            addAction(JarvisWakeWordService.ACTION_COMMAND)
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(wakeReceiver, wakeFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(wakeReceiver, wakeFilter)
        }
        wakeReceiverRegistered = true
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        }

        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 11)
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val odia = tts?.setLanguage(Locale("or", "IN"))
            if (odia == TextToSpeech.LANG_MISSING_DATA || odia == TextToSpeech.LANG_NOT_SUPPORTED)
                tts?.language = Locale("hi", "IN")

            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "jarvis_reply") {
                        runOnUiThread { resumeWakeWord() }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == "jarvis_reply") {
                        runOnUiThread { resumeWakeWord() }
                    }
                }
            })
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 32)
            setBackgroundColor(0xFF050B14.toInt())
        }
        fun text(value: String, size: Float, color: Int = 0xFFD8F7FF.toInt()): TextView =
            TextView(this).apply { this.text = value; textSize = size; setTextColor(color); setPadding(0, 12, 0, 12) }
        layout.addView(text("MAXIMUM J.A.R.V.I.S", 27f, 0xFF55D8F4.toInt()))
        layout.addView(text("ODIA PERSONAL AI • VOICE CONTROL", 12f, 0xFF8BAFBD.toInt()))
        status = text("SYSTEM READY", 16f, 0xFF63E6A5.toInt()); layout.addView(status)
        val listen = Button(this).apply { text = "🎙  TAP TO TALK"; setOnClickListener { startListening() } }
        layout.addView(listen)

        wakeButton = Button(this).apply {
            text = "START JARVIS LISTENING"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
                } else if (wakeActive) {
                    stopService(Intent(this@MainActivity, JarvisWakeWordService::class.java))
                    wakeActive = false
                    text = "START JARVIS LISTENING"
                    status.text = "WAKE WORD STOPPED"
                } else {
                    try {
                        val serviceIntent = Intent(this@MainActivity, JarvisWakeWordService::class.java)
                        if (android.os.Build.VERSION.SDK_INT >= 26) {
                            startForegroundService(serviceIntent)
                        } else {
                            startService(serviceIntent)
                        }
                        wakeActive = true
                        text = "STOP JARVIS LISTENING"
                        status.text = "LOADING WAKE WORD MODEL..."
                    } catch (e: Exception) {
                        status.text = "Could not start wake-word service"
                        wakeActive = false
                    }
                }
            }
        }
        layout.addView(wakeButton)
        heard = text("You said: —", 16f); layout.addView(heard)
        reply = text("JARVIS: ନମସ୍କାର! ମୁଁ ପ୍ରସ୍ତୁତ।", 17f); layout.addView(reply)
        layout.addView(Button(this).apply { text = "ENABLE PHONE CONTROL"; setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }})
        layout.addView(text("AI SERVER URL", 13f, 0xFF55D8F4.toInt()))
        endpoint = EditText(this).apply {
            setText(prefs.getString("endpoint", defaultEndpoint)); setTextColor(-1); setSingleLine(true)
            hint = "https://your-server/api/chat"
        }
        layout.addView(endpoint)
        layout.addView(Button(this).apply { text = "SAVE SERVER URL"; setOnClickListener {
            prefs.edit().putString("endpoint", endpoint.text.toString().trim()).apply()
            speak("Server URL save heigala.")
        }})
        layout.addView(text("Try: open YouTube • call 9876543210 • set alarm 6:00 • scroll down • back • search Odisha police", 13f, 0xFF8BAFBD.toInt()))
        scroll.addView(layout); setContentView(scroll)
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("ଏହି ଫୋନରେ voice recognition service ମିଳୁନାହିଁ।"); return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "LISTENING..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { status.text = "PROCESSING..." }
                override fun onError(error: Int) {
                    status.text = "VOICE ERROR $error"
                    resumeWakeWord()
                }
                override fun onResults(results: Bundle?) {
                    val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    heard.text = "You said: $phrase"; handle(phrase)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "or-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "or-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            sr.startListening(intent)
        }
    }

    private fun handle(raw: String) {
        val c = raw.lowercase(Locale.ROOT).trim()
        when {
            c.startsWith("remember") || c.contains("ମନେ ରଖ") -> {
                val fact = raw.replaceFirst(Regex("(?i)^remember(?: that)?\\s*"), "")
                    .replaceFirst(Regex("^ମନେ\\s*ରଖ\\s*"), "").trim()
                if (fact.isNotBlank()) {
                    memory.remember(fact)
                    say("ଠିକ୍ ଅଛି। ମୁଁ ଏହାକୁ ମନେ ରଖିଲି।")
                } else say("କ'ଣ ମନେ ରଖିବି କୁହନ୍ତୁ।")
            }
            c.contains("what do you remember") || c.contains("show memory") ||
                c.contains("recall memory") || c.contains("ମୋ କଥା ମନେ ଅଛି") -> {
                say(memory.recall())
            }
            c.contains("youtube") || c.contains("ୟୁଟ୍ୟୁବ") -> openUrl("https://youtube.com", "YouTube ଖୋଲୁଛି।")
            c.contains("whatsapp") || c.contains("ହ୍ୱାଟ୍ସଆପ୍") -> openUrl("https://wa.me/", "WhatsApp ଖୋଲୁଛି।")
            c.contains("chrome") || c.contains("browser") || c.contains("ବ୍ରାଉଜର") -> openUrl("https://google.com", "Browser ଖୋଲୁଛି।")
            c.contains("call") || c.contains("କଲ") || c.contains("ଫୋନ କର") -> {
                val number = raw.filter { it.isDigit() || it == '+' }
                if (number.count { it.isDigit() } >= 7) {
                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
                    say("କଲ୍ screen ଖୋଲୁଛି। ନମ୍ବର ଯାଞ୍ଚ କରି call କରନ୍ତୁ।")
                } else say("କାହାକୁ କଲ୍ କରିବି? ନମ୍ବର କୁହନ୍ତୁ।")
            }
            c.contains("message") || c.contains("sms") || c.contains("ମେସେଜ") -> {
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING))
                say("Message app ଖୋଲୁଛି। ପଠାଇବା ପୂର୍ବରୁ ଯାଞ୍ଚ କରନ୍ତୁ।")
            }
            c.contains("alarm") || c.contains("ଆଲାର୍ମ") -> {
                val match = Regex("(\\d{1,2})[:. ](\\d{2})").find(c)
                if (match != null) {
                    val h = match.groupValues[1].toInt().coerceIn(0,23)
                    val m = match.groupValues[2].toInt().coerceIn(0,59)
                    startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_MESSAGE, "JARVIS reminder"))
                    say("Alarm screen ଖୋଲୁଛି। Confirm କରନ୍ତୁ।")
                } else say("ସମୟ କୁହନ୍ତୁ, ଯେପରି 6:00।")
            }
            c.contains("scroll") || c.contains("ସ୍କ୍ରୋଲ") || c == "back" || c.contains("ପଛକୁ") || c == "home" -> {
                val ok = JarvisAccessibilityService.run(c)
                say(if (ok) "କରିଦେଲି।" else "Phone control enable ହୋଇଛି କି ଯାଞ୍ଚ କରନ୍ତୁ।")
            }
            c.startsWith("search ") || c.contains("ଖୋଜ") -> {
                val q = raw.removePrefix("search").trim()
                openUrl("https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"), "Search କରୁଛି।")
            }
            else -> askAi(raw)
        }
    }

    private fun openUrl(url: String, message: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); say(message) }
        catch (_: Exception) { say("App ଖୋଲିହେଲା ନାହିଁ।") }
    }

    private fun askAi(message: String) {
        status.text = "AI THINKING..."
        thread {
            try {
                val url = prefs.getString("endpoint", defaultEndpoint) ?: defaultEndpoint
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 25000
                    doOutput = true; setRequestProperty("Content-Type", "application/json")
                }
                val savedMemory = memory.contextForAi()
                val aiPrompt = """
You are MAXIMUM JARVIS, a smart personal AI assistant.
- Understand the user's intent before answering.
- ALWAYS reply in natural Odia (ଓଡ଼ିଆ), using Odia script.
- Speak like a polite, intelligent personal assistant inspired by a futuristic AI.
- Address the user as Tapan when appropriate.
- Understand English and Odia voice commands, but give Odia replies.
- Explain technical topics in simple Odia with useful examples.
- Use a few English technical words only when they are clearer than an Odia translation.
- Use saved memories when relevant.
- Never invent personal facts.
- Give practical, accurate, beginner-friendly answers.
- Keep simple answers short.
- Ask one useful question if the request is unclear.

SAVED USER MEMORIES:
$savedMemory

CURRENT USER MESSAGE:
$message
""".trimIndent()
                val body = JSONObject()
                    .put("message", aiPrompt)
                    .put("text", message)
                    .put("memory", savedMemory)
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray()) }
                val data = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                val answer = data.optString("reply", data.optString("response", data.optString("answer", "ମୁଁ ଉତ୍ତର ପାଇଲି ନାହିଁ।")))
                runOnUiThread { say(answer) }
                conn.disconnect()
            } catch (_: Exception) { runOnUiThread { say("AI server ମିଳୁନାହିଁ। Internet ଓ server URL ଯାଞ୍ଚ କରନ୍ତୁ।") } }
        }
    }

    private fun say(message: String) { reply.text = "JARVIS: $message"; status.text = "READY"; speak(message) }
    private fun resumeWakeWord() {
        if (!wakeActive) return
        sendBroadcast(Intent(JarvisWakeWordService.ACTION_RESUME).setPackage(packageName))
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
    }

    override fun onPause() {
        isVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        if (wakeReceiverRegistered) {
            unregisterReceiver(wakeReceiver)
            wakeReceiverRegistered = false
        }
        recognizer?.destroy(); tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}
