package com.vektordsp.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

private val BgCanvas = Color(0xFF0D0F12)
private val BgPanel = Color(0xFF14171C)
private val BgTrack = Color(0xFF232830)
private val BorderHairline = Color(0x14FFFFFF)
private val AmberAccent = Color(0xFFF59E0B)
private val TextPrimary = Color(0xFFF3F4F6)
private val TextMuted = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GlobalDspService.start(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = BgCanvas,
                    surface = BgPanel,
                    primary = AmberAccent,
                    onPrimary = BgCanvas,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                VektorDspScreen()
            }
        }
    }
}

@Composable
fun VektorDspScreen() {
    val context = LocalContext.current
    val settings by GlobalDspController.settings.collectAsState()
    val spectrum by GlobalDspController.spectrum.collectAsState()
    val statusText by GlobalDspController.statusText.collectAsState()

    var customPresets by remember { mutableStateOf(PresetStorage.loadCustomPresets(context)) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            GlobalDspController.startVisualizer()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(hasAudioPerm) {
        if (hasAudioPerm) {
            GlobalDspController.startVisualizer()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Scaffold(
        containerColor = BgCanvas,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgCanvas)
                    .border(1.dp, BorderHairline)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Vektor DSP",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = statusText,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        GlobalDspController.applySettings(
                            context,
                            settings.copy(bypassed = !settings.bypassed)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (settings.bypassed) BgTrack else AmberAccent,
                        contentColor = if (settings.bypassed) TextMuted else BgCanvas
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (settings.bypassed) "Bypass" else "DSP Aktif",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = BgPanel,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.GraphicEq, contentDescription = null) },
                    label = { Text("Equalizer", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmberAccent,
                        selectedTextColor = AmberAccent,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = BgTrack
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                    label = { Text("Efek DSP", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmberAccent,
                        selectedTextColor = AmberAccent,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = BgTrack
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Layers, contentDescription = null) },
                    label = { Text("Preset", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AmberAccent,
                        selectedTextColor = AmberAccent,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted,
                        indicatorColor = BgTrack
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> EqualizerTab(
                    settings = settings,
                    spectrum = spectrum,
                    hasAudioPerm = hasAudioPerm,
                    onRequestVisPerm = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onSettingsChange = { GlobalDspController.applySettings(context, it) }
                )
                1 -> EffectsTab(
                    settings = settings,
                    onSettingsChange = { GlobalDspController.applySettings(context, it) }
                )
                2 -> PresetsTab(
                    presets = customPresets + BUILTIN_PRESETS,
                    currentSettings = settings,
                    onSelectPreset = { GlobalDspController.applySettings(context, it.settings.copy(bypassed = settings.bypassed)) },
                    onOpenSave = { showSaveDialog = true },
                    onDeletePreset = { id ->
                        val next = customPresets.filterNot { it.id == id }
                        customPresets = next
                        PresetStorage.saveCustomPresets(context, next)
                    },
                    onCopyGraphicEq = {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(
                            ClipData.newPlainText("Vektor DSP GraphicEQ", PresetStorage.toGraphicEqText(settings))
                        )
                        Toast.makeText(context, "GraphicEQ disalin", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    if (showSaveDialog) {
        SavePresetDialog(
            onDismiss = { showSaveDialog = false },
            onSave = { name ->
                val newPreset = DspPreset(
                    id = "custom-${System.currentTimeMillis()}",
                    name = name,
                    category = "Kustom",
                    isCustom = true,
                    settings = settings.copy(bypassed = false)
                )
                val next = listOf(newPreset) + customPresets
                customPresets = next
                PresetStorage.saveCustomPresets(context, next)
                showSaveDialog = false
            }
        )
    }
}

@Composable
fun EqualizerTab(
    settings: DspSettings,
    spectrum: FloatArray,
    hasAudioPerm: Boolean,
    onRequestVisPerm: () -> Unit,
    onSettingsChange: (DspSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Live Global Visualizer + EQ Curve
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgPanel, RoundedCornerShape(16.dp))
                .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visualizer Global (YouTube & Sistem)", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (!hasAudioPerm) {
                    Text(
                        text = "Izinkan Visualizer",
                        color = AmberAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onRequestVisPerm() }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(BgCanvas, RoundedCornerShape(12.dp))
            ) {
                val padX = 16f
                val padY = 14f
                val w = size.width - padX * 2
                val h = size.height - padY * 2

                // Zero dB reference line
                drawLine(
                    color = Color(0x26FFFFFF),
                    start = Offset(padX, padY + h / 2f),
                    end = Offset(size.width - padX, padY + h / 2f),
                    strokeWidth = 1f
                )

                // Spectrum Bars
                val barCount = spectrum.size
                val step = w / barCount
                val barW = (step * 0.65f).coerceAtLeast(2f)
                for (i in 0 until barCount) {
                    val v = spectrum[i].coerceIn(0f, 1f)
                    val barH = v * h
                    if (barH > 1f) {
                        drawRoundRect(
                            color = if (settings.bypassed) TextMuted.copy(alpha = 0.35f) else AmberAccent.copy(alpha = 0.45f),
                            topLeft = Offset(padX + i * step, padY + h - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                }

                // EQ Curve Overlay
                val path = Path()
                settings.bands.forEachIndexed { idx, gain ->
                    val x = padX + (idx / 9f) * w
                    val y = padY + ((12f - (gain + settings.preamp).coerceIn(-12f, 12f)) / 24f) * h
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = if (settings.bypassed) TextMuted else AmberAccent,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
        }

        // 10-Band EQ Rack
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgPanel, RoundedCornerShape(16.dp))
                .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Equalizer 10-Band", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                TextButton(
                    onClick = {
                        onSettingsChange(settings.copy(bands = List(10) { 0f }, preamp = 0f))
                    }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextMuted)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset Flat", color = TextMuted, fontSize = 12.sp)
                }
            }

            // Preamp Slider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Preamp", color = TextMuted, fontSize = 12.sp, modifier = Modifier.width(58.dp))
                Slider(
                    value = settings.preamp,
                    onValueChange = {
                        val snapped = (it * 2f).roundToInt() / 2f
                        onSettingsChange(settings.copy(preamp = snapped))
                    },
                    valueRange = -12f..12f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                )
                Text(
                    text = "${if (settings.preamp > 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", settings.preamp)} dB",
                    color = AmberAccent,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.width(64.dp)
                )
            }

            // 10 Frequency Sliders
            EQ_LABELS.forEachIndexed { idx, label ->
                val gain = settings.bands.getOrElse(idx) { 0f }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = label,
                        color = TextMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(44.dp)
                    )
                    Slider(
                        value = gain,
                        onValueChange = { raw ->
                            val snapped = (raw * 2f).roundToInt() / 2f
                            val next = settings.bands.toMutableList()
                            next[idx] = snapped
                            onSettingsChange(settings.copy(bands = next))
                        },
                        valueRange = -12f..12f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = AmberAccent,
                            activeTrackColor = AmberAccent,
                            inactiveTrackColor = BgTrack
                        )
                    )
                    Text(
                        text = "${if (gain > 0) "+" else ""}${String.format(java.util.Locale.US, "%.1f", gain)}",
                        color = if (gain == 0f) TextMuted else AmberAccent,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .width(48.dp)
                            .clickable {
                                val next = settings.bands.toMutableList()
                                next[idx] = 0f
                                onSettingsChange(settings.copy(bands = next))
                            }
                    )
                }
            }
        }
    }
}

@Composable
fun EffectsTab(
    settings: DspSettings,
    onSettingsChange: (DspSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgPanel, RoundedCornerShape(16.dp))
                .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Efek Akustik & Dinamika", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

            // Bass Boost
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bass Boost", color = TextPrimary, fontSize = 13.sp)
                    Text("+${String.format(java.util.Locale.US, "%.1f", settings.bassBoost)} dB", color = AmberAccent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = settings.bassBoost,
                    onValueChange = {
                        onSettingsChange(settings.copy(bassBoost = (it * 2f).roundToInt() / 2f))
                    },
                    valueRange = 0f..12f,
                    colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                )
            }

            // Virtualizer
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Virtualizer Panggung Stereo", color = TextPrimary, fontSize = 13.sp)
                    Text("${settings.virtualizer}%", color = AmberAccent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
                Slider(
                    value = settings.virtualizer.toFloat(),
                    onValueChange = { onSettingsChange(settings.copy(virtualizer = it.roundToInt())) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                )
            }

            // Limiter Toggle & Threshold
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Peak Limiter Anti-Clip", color = TextPrimary, fontSize = 13.sp)
                    Text("Mencegah distorsi pada YouTube & musik keras", color = TextMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = settings.limiterEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(limiterEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = BgCanvas, checkedTrackColor = AmberAccent)
                )
            }

            if (settings.limiterEnabled) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ambang Batas Limiter", color = TextMuted, fontSize = 12.sp)
                        Text("${String.format(java.util.Locale.US, "%.1f", settings.limiterThreshold)} dBFS", color = AmberAccent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    Slider(
                        value = settings.limiterThreshold,
                        onValueChange = { onSettingsChange(settings.copy(limiterThreshold = (it * 2f).roundToInt() / 2f)) },
                        valueRange = -12f..0f,
                        colors = SliderDefaults.colors(thumbColor = AmberAccent, activeTrackColor = AmberAccent)
                    )
                }
            }
        }
    }
}

@Composable
fun PresetsTab(
    presets: List<DspPreset>,
    currentSettings: DspSettings,
    onSelectPreset: (DspPreset) -> Unit,
    onOpenSave: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onCopyGraphicEq: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenSave,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = BgCanvas),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan Preset", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = onCopyGraphicEq,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = TextPrimary)
                Spacer(Modifier.width(6.dp))
                Text("Salin AutoEQ", fontSize = 12.sp, color = TextPrimary)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(BgPanel, RoundedCornerShape(16.dp))
                .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(presets, key = { it.id }) { preset ->
                val isMatch = preset.settings.bands == currentSettings.bands
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPreset(preset) }
                        .background(if (isMatch) Color(0x0DFFFFFF) else Color.Transparent, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.name,
                            color = if (isMatch) AmberAccent else TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${preset.category} · ${if (preset.isCustom) "Kustom" else "Bawaan"}",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (preset.isCustom) {
                        IconButton(onClick = { onDeletePreset(preset.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgPanel,
        title = { Text("Simpan Preset Kustom", color = TextPrimary, fontSize = 16.sp) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Misal: YouTube Bass IEM", color = TextMuted) }
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberAccent, contentColor = BgCanvas)
            ) {
                Text("Simpan", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextMuted)
            }
        }
    )
}
