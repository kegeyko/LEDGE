package com.ledge.app.audio

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ledge.app.LedgeApplication
import com.ledge.app.MainActivity
import com.ledge.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioCaptureService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var mediaProjection: MediaProjection? = null
    private var visualizer: Visualizer? = null

    private val musicEngine by lazy { (application as LedgeApplication).musicEngine }
    private val softwareEffectEngine by lazy { (application as LedgeApplication).softwareEffectEngine }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCapture()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_DIRECT_MIX -> {
                softwareEffectEngine.stop()
                stopCaptureOnly()
                startForegroundWithType(
                    notification = buildNotification("Çalan müzik (direkt ses) senkronize ediliyor"),
                    isProjection = false
                )
                startDirectMixCapture()
            }

            ACTION_START_MIC -> {
                softwareEffectEngine.stop()
                stopCaptureOnly()
                startForegroundWithType(
                    notification = buildNotification("Mikrofon ile müzik senkronu aktif"),
                    isProjection = false
                )
                startMicCapture()
            }

            ACTION_START_SYSTEM -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    musicEngine.setError("Sistem sesi izni alınamadı.")
                    stopSelf()
                    return START_NOT_STICKY
                }

                softwareEffectEngine.stop()
                stopCaptureOnly()
                startForegroundWithType(
                    notification = buildNotification("Çalan müzik (sistem sesi) senkronize ediliyor"),
                    isProjection = true
                )
                startSystemAudioCapture(resultCode, resultData)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithType(notification: Notification, isProjection: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (isProjection) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startDirectMixCapture() {
        val processor = FftProcessor(SAMPLE_RATE, FFT_SIZE)
        val created = runCatching {
            val viz = Visualizer(0)
            val maxSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            viz.captureSize = maxSize
            viz.scalingMode = Visualizer.SCALING_MODE_AS_PLAYED
            viz.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (fft == null || fft.size < 4) return
                        val sensitivity = musicEngine.state.value.sensitivity
                        val frame = processor.processVisualizerFft(fft, sensitivity)
                        musicEngine.onAudioFrame(frame)
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true
            )
            viz.enabled = true
            visualizer = viz
        }

        if (created.isSuccess) {
            musicEngine.setActive(true, AudioSource.DIRECT_MIX)
        } else {
            // OEM blocked audio session 0 -> gracefully fall back to Microphone!
            startMicCapture(fallbackHint = "Direkt ses bu cihazda kısıtlı, Mikrofon moduna geçildi.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startSystemAudioCapture(resultCode: Int, resultData: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = runCatching { mgr.getMediaProjection(resultCode, resultData) }.getOrNull()
        if (projection == null) {
            musicEngine.setError("MediaProjection başlatılamadı. Direkt Müzik veya Mikrofon deneyin.")
            musicEngine.setActive(false)
            stopSelf()
            return
        }

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture()
                stopSelf()
            }
        }, null)
        mediaProjection = projection

        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FFT_SIZE * 4)

        val record = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuffer)
                .setAudioPlaybackCaptureConfig(captureConfig)
                .build()
        }.getOrNull()

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record?.release() }
            musicEngine.setError("Sistem sesi yakalanamadı (DRM kısıtlaması olabilir). Direkt Müzik veya Mikrofon deneyin.")
            musicEngine.setActive(false)
            stopSelf()
            return
        }

        audioRecord = record
        musicEngine.setActive(true, AudioSource.SYSTEM_AUDIO)
        launchReadLoop(record)
    }

    @SuppressLint("MissingPermission")
    private fun startMicCapture(fallbackHint: String? = null) {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FFT_SIZE * 4)

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer
            )
        }.getOrNull()

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record?.release() }
            musicEngine.setError("Mikrofon başlatılamadı. İzinleri kontrol edin.")
            musicEngine.setActive(false)
            stopSelf()
            return
        }

        audioRecord = record
        musicEngine.setActive(true, AudioSource.MICROPHONE, hint = fallbackHint)
        launchReadLoop(record)
    }

    private fun launchReadLoop(record: AudioRecord) {
        val processor = FftProcessor(SAMPLE_RATE, FFT_SIZE)
        val buffer = ShortArray(FFT_SIZE)
        captureJob = scope.launch {
            runCatching { record.startRecording() }.onFailure { err ->
                musicEngine.setError("Ses kaydı başlatılamadı: ${err.message}")
                musicEngine.setActive(false)
                stopSelf()
                return@launch
            }

            while (isActive) {
                val read = record.read(buffer, 0, FFT_SIZE)
                if (read > 0) {
                    val sensitivity = musicEngine.state.value.sensitivity
                    val frame = processor.process(buffer, read, sensitivity)
                    musicEngine.onAudioFrame(frame)
                }
            }
        }
    }

    private fun stopCaptureOnly() {
        captureJob?.cancel()
        captureJob = null
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    private fun stopCapture() {
        stopCaptureOnly()
        musicEngine.setActive(false)
    }

    override fun onDestroy() {
        stopCapture()
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.music_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.music_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AudioCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_led)
            .setContentTitle("LEDGE Müzik Senkronu")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Durdur", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START_DIRECT_MIX = "com.ledge.app.ACTION_START_DIRECT_MIX"
        const val ACTION_START_SYSTEM = "com.ledge.app.ACTION_START_SYSTEM"
        const val ACTION_START_MIC = "com.ledge.app.ACTION_START_MIC"
        const val ACTION_STOP = "com.ledge.app.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private const val CHANNEL_ID = "ledge_music_sync"
        private const val NOTIFICATION_ID = 1001
        private const val SAMPLE_RATE = 44100
        private const val FFT_SIZE = 1024

        fun startDirectMix(context: Context) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_START_DIRECT_MIX
            }
            context.startForegroundService(intent)
        }

        fun startSystem(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_START_SYSTEM
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            context.startForegroundService(intent)
        }

        fun startMic(context: Context) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_START_MIC
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
