package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.FileOutputStream

private data class FilterPreset(val id: String, val label: String, val saturation: Float, val contrast: Float, val warmth: Float, val mono: Boolean = false)
private val presets = listOf(
    FilterPreset("original", "原图", 1f, 1f, 0f),
    FilterPreset("vivid", "鲜明", 1.28f, 1.12f, 0f),
    FilterPreset("warm", "暖阳", 1.08f, 1.04f, 18f),
    FilterPreset("cool", "冷调", 1.04f, 1.03f, -16f),
    FilterPreset("film", "胶片", .82f, .92f, 8f),
    FilterPreset("mono", "黑白", 0f, 1.12f, 0f, true),
    FilterPreset("soft", "柔雾", .88f, .86f, 6f),
    FilterPreset("portrait", "人像", 1.08f, .96f, 5f),
    FilterPreset("sunset", "日落", 1.18f, 1.08f, 28f),
    FilterPreset("night", "夜色", 1.12f, 1.16f, -8f),
    FilterPreset("matte", "哑光", .78f, .82f, 2f),
    FilterPreset("green", "青绿", 1.14f, 1.02f, -10f)
)

@Composable
fun ImageAdjustToolScreen(imageUri: Uri?, mode: String, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(presets.first()) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var intensity by remember { mutableFloatStateOf(1f) }
    var original by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(imageUri) {
        original = imageUri?.let { uri -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
    }
    val isFilter = mode == "filter"
    val title = if (isFilter) "滤镜" else "调色"
    val effectivePreset = if (isFilter) selected else presets.first()
    val imageFilter = remember(effectivePreset, exposure, brightness, contrast, saturation, temperature, tint, intensity, isFilter) {
        buildColorFilter(effectivePreset, if (isFilter) 0f else exposure, if (isFilter) 0f else brightness, if (isFilter) 1f else contrast,
            if (isFilter) 1f else saturation, if (isFilter) 0f else temperature, if (isFilter) 0f else tint, intensity, isFilter)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text(title, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    val bitmap = original ?: run { onPick(); return@TextButton }
                    val outputBitmap = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(outputBitmap)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = imageFilter }
                    canvas.drawBitmap(bitmap, 0f, 0f, paint)
                    val file = File(context.cacheDir, "allsent_${mode}_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { outputBitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(file))
                } catch (e: Exception) { error = e.message ?: "处理失败" }
            }) { Icon(Icons.Outlined.Check, null, tint = Color.White); Text("应用", color = Color.White) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val bitmap = original
            if (bitmap != null) {
                AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                    update = { view -> view.setImageBitmap(bitmap); view.colorFilter = imageFilter },
                    modifier = Modifier.fillMaxSize())
            } else Text(if (imageUri == null) "请先选择照片" else "正在读取图片…", color = Color.White)
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState())) {
        if (isFilter) {
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets) { preset ->
                    Surface(onClick = { selected = preset }, color = if (selected.id == preset.id) Color(0xFF6758E8) else Color(0xFF303136), shape = RoundedCornerShape(10.dp)) {
                        Text(preset.label, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp), fontSize = 12.sp)
                    }
                }
            }
            SliderRow("滤镜强度", intensity, 0f..1f) { intensity = it }
        } else {
            SliderRow("曝光", exposure, -2f..2f) { exposure = it }
            SliderRow("亮度", brightness, -0.5f..0.5f) { brightness = it }
            SliderRow("对比度", contrast, 0f..2f) { contrast = it }
            SliderRow("饱和度", saturation, 0f..2f) { saturation = it }
            SliderRow("色温", temperature, -100f..100f) { temperature = it }
            SliderRow("色调", tint, -100f..100f) { tint = it }
        }
        }
        error?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(10.dp)) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(String.format("%.2f", value), color = Color(0xFFB9B4FF), fontSize = 11.sp)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private fun buildColorFilter(
    preset: FilterPreset,
    exposure: Float,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    tint: Float,
    intensity: Float,
    filterMode: Boolean
): ColorMatrixColorFilter {
    val baseSat = if (filterMode) 1f + (preset.saturation - 1f) * intensity else saturation
    val baseContrast = if (filterMode) 1f + (preset.contrast - 1f) * intensity else contrast
    val warmth = if (filterMode) preset.warmth * intensity else temperature * .48f
    val exposureGain = if (filterMode) 1f else Math.pow(2.0, exposure.toDouble()).toFloat()
    val magentaGreen = if (filterMode) 0f else tint * .36f
    val lift = if (filterMode) 0f else brightness * 255f
    val c = baseContrast * exposureGain
    val redOffset = 128f * (1f - baseContrast) * exposureGain + lift + warmth + magentaGreen * .5f
    val greenOffset = 128f * (1f - baseContrast) * exposureGain + lift - magentaGreen
    val blueOffset = 128f * (1f - baseContrast) * exposureGain + lift - warmth + magentaGreen * .5f
    val tone = ColorMatrix(floatArrayOf(
        c, 0f, 0f, 0f, redOffset,
        0f, c, 0f, 0f, greenOffset,
        0f, 0f, c, 0f, blueOffset,
        0f, 0f, 0f, 1f, 0f
    ))
    tone.postConcat(ColorMatrix().apply { setSaturation(baseSat) })
    return ColorMatrixColorFilter(tone)
}
