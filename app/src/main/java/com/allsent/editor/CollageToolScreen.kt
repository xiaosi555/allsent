package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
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
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private val collageBackgrounds = listOf(Color.White, Color(0xFF17181B), Color(0xFFF4D9DE), Color(0xFFE5E1D8), Color(0xFFDAE7E2))

@Composable
fun CollageToolScreen(images: List<Uri>, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var cells by remember { mutableIntStateOf(4) }
    var gap by remember { mutableIntStateOf(12) }
    var background by remember { mutableStateOf(Color.White) }
    var layout by remember { mutableStateOf("grid") }
    var error by remember { mutableStateOf<String?>(null) }
    val decoded = remember(images) {
        images.mapNotNull { uri -> runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull() }
    }
    val columns = if (cells <= 4) 2 else 3

    Column(Modifier.fillMaxSize().background(Color(0xFFF5F5F7)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null) }
            Text("拼图", fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    if (decoded.isEmpty()) { onPick(); return@TextButton }
                    val gapPx = gap * 3
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    val output: Bitmap
                    val canvas: Canvas
                    if (layout == "grid") {
                        val count = min(cells, decoded.size)
                        val rows = (count + columns - 1) / columns
                        val width = 1200
                        val cellW = (width - gapPx * (columns + 1)) / columns
                        val cellH = cellW
                        output = Bitmap.createBitmap(width, rows * cellH + gapPx * (rows + 1), Bitmap.Config.ARGB_8888)
                        canvas = Canvas(output)
                        canvas.drawColor(background.toArgb())
                        for (i in 0 until count) {
                            val col = i % columns
                            val row = i / columns
                            val left = gapPx + col * (cellW + gapPx)
                            val top = gapPx + row * (cellH + gapPx)
                            val bitmap = decoded[i]
                            val scale = maxOf(cellW.toFloat()/bitmap.width, cellH.toFloat()/bitmap.height)
                            val sw = (cellW/scale).toInt().coerceAtLeast(1)
                            val sh = (cellH/scale).toInt().coerceAtLeast(1)
                            val src = Rect((bitmap.width-sw)/2, (bitmap.height-sh)/2, (bitmap.width+sw)/2, (bitmap.height+sh)/2)
                            canvas.drawBitmap(bitmap, src, Rect(left, top, left+cellW, top+cellH), paint)
                        }
                    } else if (layout == "vertical") {
                        val width = 1200
                        val heights = decoded.map { (width.toFloat() * it.height / it.width).toInt().coerceAtLeast(1) }
                        val scale = min(1f, 15000f / (heights.sum() + gapPx * (decoded.size + 1)))
                        val outW = (width * scale).toInt().coerceAtLeast(1)
                        val outHeights = heights.map { (it * scale).toInt().coerceAtLeast(1) }
                        output = Bitmap.createBitmap(outW, outHeights.sum() + gapPx * (decoded.size + 1), Bitmap.Config.ARGB_8888)
                        canvas = Canvas(output)
                        canvas.drawColor(background.toArgb())
                        var top = gapPx
                        decoded.forEachIndexed { index, bitmap ->
                            val h = outHeights[index]
                            canvas.drawBitmap(bitmap, null, Rect(0, top, outW, top + h), paint)
                            top += h + gapPx
                        }
                    } else {
                        val height = 1200
                        val widths = decoded.map { (height.toFloat() * it.width / it.height).toInt().coerceAtLeast(1) }
                        val scale = min(1f, 15000f / (widths.sum() + gapPx * (decoded.size + 1)))
                        val outH = (height * scale).toInt().coerceAtLeast(1)
                        val outWidths = widths.map { (it * scale).toInt().coerceAtLeast(1) }
                        output = Bitmap.createBitmap(outWidths.sum() + gapPx * (decoded.size + 1), outH, Bitmap.Config.ARGB_8888)
                        canvas = Canvas(output)
                        canvas.drawColor(background.toArgb())
                        var left = gapPx
                        decoded.forEachIndexed { index, bitmap ->
                            val w = outWidths[index]
                            canvas.drawBitmap(bitmap, null, Rect(left, 0, left + w, outH), paint)
                            left += w + gapPx
                        }
                    }
                    val file = File(context.cacheDir, "allsent_collage_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { output.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(file))
                } catch (e: Exception) { error = e.message ?: "拼图失败" }
            }) { Icon(Icons.Outlined.Check, null); Text("完成") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("grid" to "网格", "vertical" to "竖向长图", "horizontal" to "横向长图").forEach { (key, label) ->
                FilterChip(selected = layout == key, onClick = { layout = key }, label = { Text(label, fontSize = 11.sp) })
            }
        }
        if (layout == "grid") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("格数", fontSize = 12.sp, modifier = Modifier.weight(1f))
                listOf(2, 3, 4, 6, 9).forEach { n -> TextButton(onClick = { cells = n }) { Text("$n", color = if (cells == n) Color(0xFF6758E8) else Color.DarkGray) } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("间距", fontSize = 12.sp, modifier = Modifier.width(44.dp))
            Slider(value = gap.toFloat(), onValueChange = { gap = it.toInt() }, valueRange = 0f..40f)
            Text("$gap", fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("背景", fontSize = 12.sp, modifier = Modifier.width(44.dp))
            collageBackgrounds.forEach { swatch ->
                Surface(onClick = { background = swatch }, color = swatch, shape = RoundedCornerShape(50), modifier = Modifier.padding(horizontal = 5.dp).size(23.dp),
                    border = if (background == swatch) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF6758E8)) else null) {}
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("已选 ${images.size} 张", modifier = Modifier.weight(1f), fontSize = 12.sp, color = Color.Gray)
            TextButton(onClick = onPick) { Text(if (images.isEmpty()) "选择多张图片" else "继续添加") }
        }
        if (decoded.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("选择照片，生成网格或长图拼接", color = Color.Gray) }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(if (layout == "horizontal") 2 else columns), modifier = Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(decoded) { bitmap ->
                    AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, update = { it.setImageBitmap(bitmap) }, modifier = Modifier.fillMaxWidth().aspectRatio(if (layout == "vertical") .8f else 1f))
                }
            }
        }
        error?.let { Text(it, color = Color.Red, modifier = Modifier.padding(12.dp)) }
    }
}
