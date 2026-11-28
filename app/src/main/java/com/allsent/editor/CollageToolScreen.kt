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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

@Composable
fun CollageToolScreen(images: List<Uri>, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var cells by remember { mutableIntStateOf(4) }
    var gap by remember { mutableIntStateOf(12) }
    var background by remember { mutableStateOf(Color.White) }
    var error by remember { mutableStateOf<String?>(null) }
    val decoded = remember(images) {
        images.mapNotNull { uri -> runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull() }
    }
    val columns = if (cells <= 2) 2 else if (cells <= 4) 2 else 3

    Column(Modifier.fillMaxSize().background(Color(0xFFF5F5F7)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null) }
            Text("拼图", fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    if (decoded.isEmpty()) { onPick(); return@TextButton }
                    val count = min(cells, decoded.size)
                    val width = 1200
                    val rows = (count + columns - 1) / columns
                    val cellW = (width - gap * (columns + 1)) / columns
                    val cellH = cellW
                    val output = Bitmap.createBitmap(width, rows * cellH + gap * (rows + 1), Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(output)
                    val bg = Paint().apply { color = android.graphics.Color.WHITE }
                    canvas.drawColor(android.graphics.Color.WHITE)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    for (i in 0 until count) {
                        val col = i % columns
                        val row = i / columns
                        val left = gap + col * (cellW + gap)
                        val top = gap + row * (cellH + gap)
                        val bitmap = decoded[i]
                        val scale = maxOf(cellW.toFloat()/bitmap.width, cellH.toFloat()/bitmap.height)
                        val sw = (cellW/scale).toInt().coerceAtLeast(1)
                        val sh = (cellH/scale).toInt().coerceAtLeast(1)
                        val src = Rect((bitmap.width-sw)/2, (bitmap.height-sh)/2, (bitmap.width+sw)/2, (bitmap.height+sh)/2)
                        canvas.drawBitmap(bitmap, src, Rect(left, top, left+cellW, top+cellH), paint)
                    }
                    val file = File(context.cacheDir, "allsent_collage_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { output.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(file))
                } catch (e: Exception) { error = e.message ?: "拼图失败" }
            }) { Icon(Icons.Outlined.Check, null); Text("完成") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("模板格数", fontSize = 12.sp, modifier = Modifier.weight(1f))
            listOf(2, 3, 4, 6, 9).forEach { n ->
                TextButton(onClick = { cells = n }) { Text("$n", color = if (cells == n) Color(0xFF6758E8) else Color.DarkGray) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("边距", fontSize = 12.sp, modifier = Modifier.width(44.dp))
            Slider(value = gap.toFloat(), onValueChange = { gap = it.toInt() }, valueRange = 0f..40f)
            Text("$gap", fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("已选 ${images.size} 张图片", modifier = Modifier.weight(1f), fontSize = 12.sp, color = Color.Gray)
            TextButton(onClick = onPick) { Text(if (images.isEmpty()) "选择多张图片" else "继续添加") }
        }
        if (decoded.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("选择 2 张或更多照片，生成网格拼图", color = Color.Gray) }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(columns), modifier = Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(decoded) { bitmap ->
                    AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, update = { it.setImageBitmap(bitmap) }, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
                }
            }
        }
        error?.let { Text(it, color = Color.Red, modifier = Modifier.padding(12.dp)) }
    }
}
