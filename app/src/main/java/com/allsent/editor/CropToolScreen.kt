package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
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
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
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

private data class RatioOption(val label: String, val ratio: Float?)
private val cropRatios = listOf(RatioOption("自由/原图", null), RatioOption("1:1", 1f), RatioOption("3:4", .75f), RatioOption("4:3", 4f/3f), RatioOption("9:16", 9f/16f), RatioOption("16:9", 16f/9f))

@Composable
fun CropToolScreen(imageUri: Uri?, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var ratio by remember { mutableStateOf<Float?>(null) }
    var rotation by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text("裁剪", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                val source = imageUri
                if (source == null) { onPick(); return@TextButton }
                try {
                    val bitmap = context.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it) }
                        ?: throw IllegalArgumentException("无法读取图片")
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()); postScale(if (flipH) -1f else 1f, 1f) }
                    val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    val targetRatio = ratio
                    val cropped = if (targetRatio == null) transformed else {
                        val sourceRatio = transformed.width.toFloat() / transformed.height
                        val w: Int
                        val h: Int
                        if (sourceRatio > targetRatio) { h = transformed.height; w = (h * targetRatio).toInt().coerceAtLeast(1) }
                        else { w = transformed.width; h = (w / targetRatio).toInt().coerceAtLeast(1) }
                        Bitmap.createBitmap(transformed, (transformed.width-w)/2, (transformed.height-h)/2, w, h)
                    }
                    val output = File(context.cacheDir, "allsent_crop_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(output).use { cropped.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(output))
                } catch (e: Exception) { errorMessage = e.message ?: "裁剪失败" }
            }) { Icon(Icons.Outlined.Check, null, tint = Color.White); Text("应用", color = Color.White) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            if (imageUri != null) AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } }, update = { it.setImageURI(imageUri) }, modifier = Modifier.fillMaxSize())
            else Text("请先从相册选择照片", color = Color.White)
        }
        Text("裁剪比例", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 18.dp, bottom = 8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cropRatios) { item ->
                Surface(onClick = { ratio = item.ratio }, color = if (ratio == item.ratio) Color(0xFF6758E8) else Color(0xFF303136), shape = RoundedCornerShape(10.dp)) {
                    Text(item.label, color = Color.White, modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp), fontSize = 12.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { rotation = (rotation + 270) % 360 }) { Icon(Icons.Outlined.RotateLeft, null, tint = Color.White); Text("左旋", color = Color.White) }
            TextButton(onClick = { rotation = (rotation + 90) % 360 }) { Icon(Icons.Outlined.RotateRight, null, tint = Color.White); Text("右旋", color = Color.White) }
            TextButton(onClick = { flipH = !flipH }) { Icon(Icons.Outlined.Flip, null, tint = Color.White); Text("水平镜像", color = Color.White) }
        }
        errorMessage?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(12.dp)) }
    }
}
