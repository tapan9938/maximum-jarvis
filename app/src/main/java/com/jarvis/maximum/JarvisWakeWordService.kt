package com.jarvis.maximum

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.RecognitionListener
import java.io.File
import java.net.URL
import java.util.zip.ZipInputStream

class JarvisWakeWordService : Service(), RecognitionListener {

    companion object {
        const val ACTION_WAKE = "com.jarvis.maximum.WAKE_WORD"
        const val ACTION_STOP = "com.jarvis.maximum.STOP_WAKE_WORD"
        const val ACTION_RESUME = "com.jarvis.maximum.RESUME_WAKE_WORD"
        private const val CHANNEL_ID = "jarvis_wake_channel"
        private const val NOTIFICATION_ID = 7001
        private const val MODEL_URL =
            "https://github.com/tapan9938/maximum-jarvis/releases/download/v0.1-wakeword/vosk-lgraph.zip"
    }

    private var speechService: SpeechService? = null
    private var model: Model? = null
    @Volatile private var triggered = false

    private val resumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_RESUME && triggered && model != null) {
                startWakeListening()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification())
        val filter = IntentFilter(ACTION_RESUME)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(resumeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(resumeReceiver, filter)
        }
        Thread {
            try {
                val base = File(filesDir, "jarvis-wakeword")
                if (!base.exists()) base.mkdirs()

                var modelDir = base.listFiles()?.firstOrNull {
                    it.isDirectory && File(it, "am").exists()
                }

                if (modelDir == null) {
                    val zip = File(base, "model.zip")
                    URL(MODEL_URL).openStream().use { input ->
                        zip.outputStream().use { output -> input.copyTo(output) }
                    }

                    ZipInputStream(zip.inputStream().buffered()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val out = File(base, entry.name).canonicalFile
                            if (!out.path.startsWith(base.canonicalPath + File.separator)) {
                                throw SecurityException("Invalid model archive")
                            }
                            if (entry.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                out.outputStream().use { zis.copyTo(it) }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                    zip.delete()
                    modelDir = base.listFiles()?.firstOrNull {
                        it.isDirectory && File(it, "am").exists()
                    }
                }

                if (modelDir == null) throw IllegalStateException("Vosk model not found")

                model = Model(modelDir.absolutePath)
                startWakeListening()

            } catch (e: Exception) {
                stopSelf()
            }
        }.start()
    }

    private fun startWakeListening() {
        val loadedModel = model ?: return
        triggered = false
        val recognizer = Recognizer(loadedModel, 16000.0f, "[\"jarvis\"]")
        speechService = SpeechService(recognizer, 16000.0f)
        speechService?.startListening(this)
    }

    override fun onPartialResult(hypothesis: String?) {
        checkWakeWord(hypothesis)
    }

    override fun onResult(hypothesis: String?) {
        checkWakeWord(hypothesis)
    }

    private fun checkWakeWord(value: String?) {
        if (triggered || value.isNullOrBlank()) return
        try {
            val json = JSONObject(value)
            val text = json.optString("text") + " " + json.optString("partial")
            if (text.contains(Regex("\\bjarvis\\b", RegexOption.IGNORE_CASE))) {
                triggered = true
                speechService?.stop()
                speechService = null
                sendBroadcast(Intent(ACTION_WAKE).setPackage(packageName))
            }
        } catch (_: Exception) {
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        checkWakeWord(hypothesis)
    }

    override fun onError(exception: Exception?) {
        stopSelf()
    }

    override fun onTimeout() {
        if (!triggered) speechService?.startListening(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(resumeReceiver)
        } catch (_: Exception) {
        }
        speechService?.stop()
        speechService = null
        model?.close()
        model = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS Wake Word",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("MAXIMUM JARVIS")
                .setContentText("Wake-word listening is active")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("MAXIMUM JARVIS")
                .setContentText("Wake-word listening is active")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .build()
        }
    }
}
