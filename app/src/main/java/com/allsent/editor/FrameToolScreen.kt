package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val frameColors = listOf(Color.White, Color(0xFF17181B), Color(0xFFF3E9DC), Color(0xFFF1D8DF), Color(0xFFDCE8E1), Color(0xFFE1E7F2))

@Composable
fun FrameToolScreen(imageUri: Uri?, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var source by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var paddingRatio by remember { mutableFloatStateOf(.08f) }
    var cornerRatio by remember { mutableFloatStateOf(.02f) }
    var background by remember { mutableStateOf(Color.White) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(imageUri, paddingRatio, cornerRatio, background) {
        preview = withContext(Dispatchers.IO) {
            val original = source ?: imageUri?.let { uri -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
            if (original != null) {
                source = original
                createFramedBitmap(original, paddingRatio, cornerRatio, background.toArgb())
            } else null
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text("边框背景", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                val result = preview
                if (result == null) { onPick(); return@TextButton }
                runCatching { exportBitmapToGallery(context, result, "frame") }
                    .onSuccess(onApplied)
                    .onFailure { error = it.message ?: "导出失败" }
            }) { Icon(Icons.Outlined.Check, null, tint = Color.White); Text("应用", color = Color.White) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val image = preview
            if (image != null) AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } }, update = { it.setImageBitmap(image) }, modifier = Modifier.fillMaxSize())
            else Text(if (imageUri == null) "先选择一张照片" else "正在生成预览…", color = Color.White)
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF24252A), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("留白", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(50.dp))
                Slider(value = paddingRatio, onValueChange = { paddingRatio = it }, valueRange = 0f..0.25f)
                Text("${(paddingRatio * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("圆角", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(50.dp))
                Slider(value = cornerRatio, onValueChange = { cornerRatio = it }, valueRange = 0f..0.15f)
                Text("${(cornerRatio * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
            }
            Text("背景颜色", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(frameColors) { swatch ->
                    Surface(onClick = { background = swatch }, color = swatch, shape = RoundedCornerShape(50), modifier = Modifier.size(28.dp),
                        border = if (background == swatch) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF9C8CFF)) else null) {}
                }
            }
            error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 11.sp) }
        }
    }
}

private fun createFramedBitmap(source: Bitmap, paddingRatio: Float, cornerRatio: Float, background: Int): Bitmap {
    val padding = (source.width.coerceAtMost(source.height) * paddingRatio).toInt()
    val width = source.width + padding * 2
    val height = source.height + padding * 2
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(background)
    val radius = source.width.coerceAtMost(source.height) * cornerRatio
    val rect = RectF(padding.toFloat(), padding.toFloat(), (padding + source.width).toFloat(), (padding + source.height).toFloat())
    val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.save()
    canvas.clipPath(path)
    canvas.drawBitmap(source, null, rect, paint)
    canvas.restore()
    return output
}
