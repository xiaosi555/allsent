package com.allsent.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.widget.ImageView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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

private data class TextLayer(
    val id: Int,
    val text: String,
    val x: Float = .5f,
    val y: Float = .5f,
    val size: Float = 30f,
    val color: Int = 0xFFFFFFFF.toInt(),
    val opacity: Float = 1f,
    val visible: Boolean = true
)
private val layerPalette = listOf(0xFFFFFFFF.toInt(), 0xFF202124.toInt(), 0xFFFFD54F.toInt(), 0xFFFF6B8A.toInt(), 0xFF64B5F6.toInt(), 0xFF81C784.toInt())

@Composable
fun LayerToolScreen(imageUri: Uri?, onBack: () -> Unit, onPick: () -> Unit, onApplied: (Uri) -> Unit) {
    val context = LocalContext.current
    var bitmap by remember(imageUri) { mutableStateOf<Bitmap?>(null) }
    var layers by remember { mutableStateOf(listOf(TextLayer(1, "新建文字图层"))) }
    var selectedId by remember { mutableIntStateOf(1) }
    var nextId by remember { mutableIntStateOf(2) }
    var error by remember { mutableStateOf<String?>(null) }
    val selected = layers.firstOrNull { it.id == selectedId }
    LaunchedEffect(imageUri) {
        bitmap = imageUri?.let { uri -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }
    }
    fun updateLayer(id: Int, transform: (TextLayer) -> TextLayer) {
        layers = layers.map { if (it.id == id) transform(it) else it }
    }
    fun moveLayer(id: Int, direction: Int) {
        val from = layers.indexOfFirst { it.id == id }
        val to = (from + direction).coerceIn(0, layers.lastIndex)
        if (from >= 0 && from != to) {
            val reordered = layers.toMutableList()
            val item = reordered.removeAt(from)
            reordered.add(to, item)
            layers = reordered
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text("图层编辑", color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    val source = bitmap ?: run { onPick(); return@TextButton }
                    val output = source.copy(Bitmap.Config.ARGB_8888, true)
                    val canvas = Canvas(output)
                    layers.filter { it.visible }.forEach { layer ->
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = layer.color
                            alpha = (layer.opacity * 255).toInt().coerceIn(0, 255)
                            textSize = layer.size * output.width / 360f
                            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                            textAlign = Paint.Align.LEFT
                            setShadowLayer(2f * output.width / 360f, 1f, 1f, android.graphics.Color.BLACK)
                        }
                        canvas.drawText(layer.text, layer.x * output.width, layer.y * output.height + paint.textSize, paint)
                    }
                    val file = File(context.cacheDir, "allsent_layers_${System.currentTimeMillis()}.jpg")
                    FileOutputStream(file).use { output.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    onApplied(Uri.fromFile(file))
                } catch (e: Exception) { error = e.message ?: "合成失败" }
            }) { Icon(Icons.Outlined.Check, null, tint = Color.White); Text("合成", color = Color.White) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(10.dp), contentAlignment = Alignment.TopStart) {
            val source = bitmap
            if (source != null) {
                AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } }, update = { it.setImageBitmap(source) }, modifier = Modifier.fillMaxSize())
                layers.filter { it.visible }.forEach { layer ->
                    key(layer.id) {
                        Text(layer.text, color = Color(layer.color).copy(alpha = layer.opacity), fontSize = layer.size.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.offset { IntOffset((layer.x * constraints.maxWidth).roundToInt(), (layer.y * constraints.maxHeight).roundToInt()) }
                                .pointerInput(layer.id, constraints.maxWidth, constraints.maxHeight) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        updateLayer(layer.id) {
                                            it.copy(
                                                x = (it.x + drag.x / constraints.maxWidth.coerceAtLeast(1)).coerceIn(.02f, .98f),
                                                y = (it.y + drag.y / constraints.maxHeight.coerceAtLeast(1)).coerceIn(.04f, .96f)
                                            )
                                        }
                                    }
                                }
                        )
                    }
                }
            } else Text(if (imageUri == null) "先选择一张照片" else "正在读取图片…", color = Color.White)
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF24252A), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("图层列表", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    val id = nextId++
                    layers = layers + TextLayer(id, "新建图层", y = (.35f + layers.size * .08f).coerceAtMost(.85f))
                    selectedId = id
                }) { Icon(Icons.Outlined.Add, "添加图层", tint = Color.White) }
            }
            LazyColumn(Modifier.heightIn(max = 116.dp)) {
                items(layers.asReversed(), key = { it.id }) { layer ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).background(if (selectedId == layer.id) Color(0xFF383943) else Color.Transparent, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { updateLayer(layer.id) { it.copy(visible = !it.visible) } }) {
                            Icon(if (layer.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, null, tint = Color.LightGray)
                        }
                        Text(layer.text.ifBlank { "空白图层" }, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { selectedId = layer.id }) { Icon(Icons.Outlined.Edit, "编辑", tint = if (selectedId == layer.id) Color(0xFFB9B0FF) else Color.LightGray) }
                        IconButton(onClick = { moveLayer(layer.id, 1) }) { Icon(Icons.Outlined.KeyboardArrowUp, "上移图层", tint = Color.LightGray) }
                        IconButton(onClick = { moveLayer(layer.id, -1) }) { Icon(Icons.Outlined.KeyboardArrowDown, "下移图层", tint = Color.LightGray) }
                        IconButton(onClick = {
                            val copy = layer.copy(id = nextId++, y = (layer.y + .06f).coerceAtMost(.95f))
                            layers = layers + copy
                            selectedId = copy.id
                        }) { Icon(Icons.Outlined.ContentCopy, "复制", tint = Color.LightGray) }
                        IconButton(onClick = { layers = layers.filterNot { it.id == layer.id }; if (selectedId == layer.id) selectedId = layers.lastOrNull()?.id ?: -1 }) { Icon(Icons.Outlined.DeleteOutline, "删除", tint = Color.LightGray) }
                    }
                }
            }
            if (selected != null) {
                Spacer(Modifier.height(6.dp))
                BasicTextField(value = selected.text, onValueChange = { value -> updateLayer(selected.id) { it.copy(text = value) } },
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF35363D), RoundedCornerShape(8.dp)).padding(10.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("字号", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                    Slider(value = selected.size, onValueChange = { v -> updateLayer(selected.id) { it.copy(size = v) } }, valueRange = 12f..72f)
                    Text(selected.size.toInt().toString(), color = Color.White, fontSize = 10.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("透明度", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                    Slider(value = selected.opacity, onValueChange = { v -> updateLayer(selected.id) { it.copy(opacity = v) } }, valueRange = 0f..1f)
                    Text("${(selected.opacity*100).toInt()}%", color = Color.White, fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    layerPalette.forEach { swatch ->
                        Surface(onClick = { updateLayer(selected.id) { it.copy(color = swatch) } }, shape = RoundedCornerShape(50), color = Color(swatch), modifier = Modifier.size(23.dp), border = if (selected.color == swatch) BorderStroke(2.dp, Color(0xFF9C8CFF)) else null) {}
                    }
                }
            }
            error?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 11.sp) }
        }
    }
}
