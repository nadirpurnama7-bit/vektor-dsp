package com.vektordsp.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.roundToInt

@RequiresApi(Build.VERSION_CODES.P)
private object Api28DynamicsHelper {
    private var dp: DynamicsProcessing? = null

    fun attach(): Boolean {
        return try {
            if (dp == null) {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    true, 10,
                    false, 0,
                    false, 0,
                    true
                )
                    .setPreferredFrameDuration(10.0f)
                    .build()

                dp = DynamicsProcessing(0, 0, cfg).apply {
                    enabled = true
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun apply(next: DspSettings) {
        val engine = dp ?: return
        try {
            engine.enabled = !next.bypassed
            engine.setInputGainAllChannelsTo(next.preamp)
            for (i in 0 until 10) {
                val gain = next.bands.getOrElse(i) { 0f }
                engine.setPreEqBandAllChannelsTo(
                    i,
                    DynamicsProcessing.EqBand(true, EQ_CUTOFF_FREQS[i], gain)
                )
            }
            val limiter = DynamicsProcessing.Limiter(
                true,
                next.limiterEnabled,
                0,
                2.0f,
                80.0f,
                10.0f,
                next.limiterThreshold,
                0.0f
            )
            engine.setLimiterAllChannelsTo(limiter)
        } catch (_: Throwable) {
        }
    }

    fun release() {
        try {
            dp?.release()
        } catch (_: Throwable) {
        }
        dp = null
    }
}

object GlobalDspController {
    private val _settings = MutableStateFlow(BUILTIN_PRESETS[1].settings)
    val settings: StateFlow<DspSettings> = _settings.asStateFlow()

    private val _spectrum = MutableStateFlow(FloatArray(48) { 0f })
    val spectrum: StateFlow<FloatArray> = _spectrum.asStateFlow()

    private val _statusText = MutableStateFlow("Siap")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private var useApi28Dynamics = false
    private var legacyEq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var visualizer: Visualizer? = null

    fun initEngine(context: Context) {
        val loaded = PresetStorage.loadActiveSettings(context)
        _settings.value = loaded
        attachGlobalEffects()
        applySettings(context, loaded)
    }

    private fun attachGlobalEffects() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (Api28DynamicsHelper.attach()) {
                useApi28Dynamics = true
                _statusText.value = "Global Audio Session 0 (10-Band) Aktif"
            }
        }

        if (!useApi28Dynamics) {
            try {
                if (legacyEq == null) {
                    legacyEq = Equalizer(0, 0).apply { enabled = true }
                }
                val hwBands = legacyEq?.numberOfBands?.toInt() ?: 5
                _statusText.value = "Global Audio Session 0 (${hwBands}-Band Android 7/8) Aktif"
            } catch (t: Throwable) {
                _statusText.value = "Perangkat membatasi Global EQ (${t.message ?: "error"})"
            }
        }

        try {
            if (bassBoost == null) {
                bassBoost = BassBoost(0, 0).apply { enabled = true }
            }
        } catch (_: Throwable) {
            bassBoost = null
        }

        try {
            if (virtualizer == null) {
                virtualizer = Virtualizer(0, 0).apply { enabled = true }
            }
        } catch (_: Throwable) {
            virtualizer = null
        }
    }

    private fun interpolate10BandDb(targetHz: Float, bands: List<Float>, preamp: Float): Float {
        if (targetHz <= EQ_FREQUENCIES.first()) return bands.first() + preamp
        if (targetHz >= EQ_FREQUENCIES.last()) return bands.last() + preamp
        val logTarget = ln(targetHz.toDouble())
        for (i in 0 until EQ_FREQUENCIES.size - 1) {
            val f0 = EQ_FREQUENCIES[i].toDouble()
            val f1 = EQ_FREQUENCIES[i + 1].toDouble()
            if (targetHz >= f0 && targetHz <= f1) {
                val t = ((logTarget - ln(f0)) / (ln(f1) - ln(f0))).toFloat()
                return bands[i] + (bands[i + 1] - bands[i]) * t + preamp
            }
        }
        return preamp
    }

    fun startVisualizer(): Boolean {
        return try {
            if (visualizer != null) return true
            val size = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            val vis = Visualizer(0)
            vis.captureSize = size
            vis.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        v: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        v: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (fft == null || fft.size < 4) return
                        val bins = fft.size / 2
                        val bars = FloatArray(48)
                        for (i in 0 until 48) {
                            val startBin = (1 + (i * i * (bins - 2)) / (48 * 48)).coerceIn(1, bins - 1)
                            val endBin = (1 + ((i + 1) * (i + 1) * (bins - 2)) / (48 * 48)).coerceIn(startBin, bins - 1)
                            var maxMag = 0f
                            for (b in startBin..endBin) {
                                val re = fft[2 * b].toFloat()
                                val im = fft[2 * b + 1].toFloat()
                                val mag = hypot(re, im)
                                if (mag > maxMag) maxMag = mag
                            }
                            val norm = (log10(1f + maxMag) / 2.25f).coerceIn(0f, 1f)
                            bars[i] = norm
                        }
                        _spectrum.value = bars
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true
            )
            vis.enabled = true
            visualizer = vis
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun applySettings(context: Context, next: DspSettings) {
        _settings.value = next
        PresetStorage.saveActiveSettings(context, next)

        if (useApi28Dynamics && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Api28DynamicsHelper.apply(next)
        } else {
            legacyEq?.let { eq ->
                try {
                    eq.enabled = !next.bypassed
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val count = eq.numberOfBands.toInt()
                    for (b in 0 until count) {
                        val centerHz = (eq.getCenterFreq(b.toShort()) / 1000f).coerceAtLeast(20f)
                        val db = interpolate10BandDb(centerHz, next.bands, next.preamp)
                        val mb = (db * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(b.toShort(), mb)
                    }
                } catch (_: Throwable) {
                }
            }
        }

        try {
            bassBoost?.let { bb ->
                bb.enabled = !next.bypassed && next.bassBoost > 0.1f
                if (bb.strengthSupported) {
                    val strength = ((next.bassBoost / 12f) * 1000f).toInt().coerceIn(0, 1000).toShort()
                    bb.setStrength(strength)
                }
            }
        } catch (_: Throwable) {
        }

        try {
            virtualizer?.let { vz ->
                vz.enabled = !next.bypassed && next.virtualizer > 0
                if (vz.strengthSupported) {
                    val strength = (next.virtualizer * 10).coerceIn(0, 1000).toShort()
                    vz.setStrength(strength)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Throwable) {
        }
        visualizer = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Api28DynamicsHelper.release()
        }

        try {
            legacyEq?.release()
        } catch (_: Throwable) {
        }
        legacyEq = null

        try {
            bassBoost?.release()
        } catch (_: Throwable) {
        }
        bassBoost = null

        try {
            virtualizer?.release()
        } catch (_: Throwable) {
        }
        virtualizer = null
    }
}

class GlobalDspService : Service() {
    companion object {
        private const val CHANNEL_ID = "vektor_dsp_foreground"
        private const val NOTIF_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, GlobalDspService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
        GlobalDspController.initEngine(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        GlobalDspController.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Vektor DSP Global Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menjaga Equalizer DSP Global aktif untuk YouTube & pemutar musik"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Vektor DSP Aktif")
            .setContentText("Equalizer Global memproses audio sistem (YouTube & Musik)")
            .setSmallIcon(R.drawable.ic_vektor_logo)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
}
