package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private val stickerColors = listOf(Color.White, Color.Black, Color(0xFFFFD54F), Color(0xFFFF6B8A), Color(0xFF64B5F6), Color(0xFF81C784))

@Composable
fun TextStickerToolScreen(imageUri: Uri?, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var bitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var text by remember { mutableStateOf("在这里输入文字") }
    var color by remember { mutableStateOf(Color.White) }
    var fontSize by remember { mutableFloatStateOf(32f) }
    var x by remember { mutableFloatStateOf(.5f) }
    var y by remember { mutableFloatStateOf(.5f) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(imageUri) {
        bitmap = imageUri?.let { uri -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text("文字贴纸", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    val source = bitmap ?: run { onPick(); return@TextButton }
                    val result = source.copy(Bitmap.Config.ARGB_8888, true)
                    val canvas = Canvas(result)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = color.toArgbInt()
                        textSize = fontSize * result.width / 360f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        setShadowLayer(3f * result.width / 360f, 1f, 2f, android.graphics.Color.BLACK)
                    }
                    val lines = text.split("\n")
                    val lineHeight = paint.textSize * 1.25f
                    val centerX = x * result.width
                    val firstBaseline = y * result.height - (lines.size - 1) * lineHeight / 2f
                    lines.forEachIndexed { index, line -> canvas.drawText(line, centerX, firstBaseline + index * lineHeight, paint) }
                    val file = File(context.cacheDir, "allsent_text_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { result.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(file))
                } catch (e: Exception) { error = e.message ?: "导出失败" }
            }) { Icon(Icons.Outlined.Check, null, tint = Color.White); Text("完成", color = Color.White) }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            val preview = bitmap
            if (preview != null) {
                AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } }, update = { it.setImageBitmap(preview) }, modifier = Modifier.fillMaxSize())
                Text(
                    text = text.ifBlank { " " },
                    color = color,
                    fontSize = fontSize.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.offset {
                        IntOffset((x * constraints.maxWidth).roundToInt(), (y * constraints.maxHeight).roundToInt())
                    }.pointerInput(constraints.maxWidth, constraints.maxHeight) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            x = (x + drag.x / constraints.maxWidth.coerceAtLeast(1)).coerceIn(.05f, .95f)
                            y = (y + drag.y / constraints.maxHeight.coerceAtLeast(1)).coerceIn(.05f, .95f)
                        }
                    }
                )
            } else {
                Text(if (imageUri == null) "先选择一张照片" else "正在读取图片…", color = Color.White)
            }
        }

        Column(Modifier.fillMaxWidth().background(Color(0xFF222328), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).padding(16.dp)) {
            Text("文字内容", color = Color.White, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = text, onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().background(Color(0xFF35363D), RoundedCornerShape(10.dp)).padding(12.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp),
                decorationBox = { inner -> if (text.isEmpty()) Text("输入文字或选择贴纸", color = Color.Gray); inner() }
            )
            Spacer(Modifier.height(10.dp))
            Text("快捷贴纸", color = Color.LightGray, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("❤️", "✨", "🌿", "☀️", "🎀", "☁️").forEach { emoji ->
                    TextButton(onClick = { text = emoji }) { Text(emoji, fontSize = 21.sp) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("字号", color = Color.White, fontSize = 12.sp, modifier = Modifier.width(42.dp))
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 14f..64f)
                Text(fontSize.toInt().toString(), color = Color.White, fontSize = 11.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("颜色", color = Color.White, fontSize = 12.sp)
                stickerColors.forEach { swatch ->
                    Surface(onClick = { color = swatch }, shape = RoundedCornerShape(50), color = swatch,
                        modifier = Modifier.size(25.dp), border = if (color == swatch) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF9C8CFF)) else null) {}
                }
            }
            error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 11.sp) }
        }
    }
}

private fun Color.toArgbInt(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)
