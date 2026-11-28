package com.allsent.editor

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color as UiColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

private enum class Page { HOME, EDITOR, CROP, FILTER, ADJUST, COLLAGE }
private enum class FilterPreset(val label: String, val saturation: Float, val contrast: Float, val warmth: Float) {
    ORIGINAL("原图", 1f, 1f, 0f),
    VIVID("鲜明", 1.28f, 1.12f, 0f),
    FILM("胶片", 0.88f, 1.08f, 0.08f),
    WARM("暖阳", 1.08f, 1.02f, 0.16f),
    COOL("冷调", 0.94f, 1.06f, -0.12f),
    MONO("黑白", 0f, 1.15f, 0f)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AllsentApp() }
    }
}

@Composable
private fun AllsentApp() {
    val context = LocalContext.current
    var page by remember { mutableStateOf(Page.HOME) }
    var afterPickPage by remember { mutableStateOf(Page.EDITOR) }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var second by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var cropRatio by remember { mutableStateOf("自由") }
    var filter by remember { mutableStateOf(FilterPreset.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var collageGap by remember { mutableFloatStateOf(8f) }

    fun refresh() {
        val input = source ?: return
        val cropped = PhotoProcessor.crop(input, cropRatio)
        preview = PhotoProcessor.adjust(cropped, brightness, contrast, saturation, filter)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bmp = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bmp != null) {
                source = bmp.copy(Bitmap.Config.ARGB_8888, true)
                preview = bmp.copy(Bitmap.Config.ARGB_8888, true)
                filter = FilterPreset.ORIGINAL
                brightness = 0f; contrast = 1f; saturation = 1f; cropRatio = "自由"
                page = afterPickPage
            } else Toast.makeText(context, "图片读取失败，请重新选择", Toast.LENGTH_SHORT).show()
        }
    }
    val pickCollage = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val bitmaps = uris.take(9).mapNotNull { uri ->
            runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        if (bitmaps.isNotEmpty()) {
            source = bitmaps.first()
            second = bitmaps.getOrNull(1)
            preview = PhotoProcessor.collage(bitmaps, collageGap.toInt())
            page = Page.COLLAGE
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = UiColor(0xFF262626),
            secondary = UiColor(0xFF777777),
            background = UiColor(0xFFF7F7F5),
            surface = UiColor.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = UiColor(0xFFF7F7F5)) {
            when (page) {
                Page.HOME -> HomePage(
                    onPick = { afterPickPage = Page.EDITOR; pickImage.launch("image/*") },
                    onCrop = { afterPickPage = Page.CROP; pickImage.launch("image/*") },
                    onFilter = { afterPickPage = Page.FILTER; pickImage.launch("image/*") },
                    onAdjust = { afterPickPage = Page.ADJUST; pickImage.launch("image/*") },
                    onCollage = { pickCollage.launch(arrayOf("image/*")) }
                )
                Page.EDITOR -> EditorPage(
                    bitmap = preview,
                    onBack = { page = Page.HOME },
                    onSave = {
                        val image = preview
                        if (image != null) {
                            val saved = PhotoProcessor.save(context, image)
                            Toast.makeText(context, if (saved) "已保存到相册" else "保存失败", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCrop = { page = Page.CROP },
                    onFilter = { page = Page.FILTER },
                    onAdjust = { page = Page.ADJUST },
                    onCollage = { pickCollage.launch(arrayOf("image/*")) },
                    onReplace = { afterPickPage = Page.EDITOR; pickImage.launch("image/*") }
                )
                Page.CROP -> ToolPage(
                    title = "裁剪",
                    bitmap = preview,
                    onBack = { page = Page.EDITOR },
                    onApply = { refresh(); page = Page.EDITOR }
                ) {
                    Text("裁剪比例", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("自由", "原始", "1:1", "4:3", "3:4", "16:9", "9:16").forEach { ratio ->
                            ChoiceChip(ratio, cropRatio == ratio) { cropRatio = ratio; refresh() }
                        }
                    }
                    Text("支持常用比例与居中裁剪；后续可继续扩展自由拖拽裁剪框、旋转和翻转。", color = UiColor.Gray, fontSize = 12.sp)
                }
                Page.FILTER -> ToolPage(
                    title = "滤镜",
                    bitmap = preview,
                    onBack = { page = Page.EDITOR },
                    onApply = { refresh(); page = Page.EDITOR }
                ) {
                    Text("胶片与相机预设", fontWeight = FontWeight.SemiBold)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterPreset.values().toList().chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { preset ->
                                    Box(Modifier.weight(1f)) {
                                        ChoiceChip(preset.label, filter == preset) {
                                            filter = preset
                                            refresh()
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Text("滤镜实时作用于当前照片，可与调色参数叠加。", color = UiColor.Gray, fontSize = 12.sp)
                }
                Page.ADJUST -> ToolPage(
                    title = "调色",
                    bitmap = preview,
                    onBack = { page = Page.EDITOR },
                    onApply = { refresh(); page = Page.EDITOR }
                ) {
                    SliderControl("亮度", brightness, -0.5f..0.5f) { brightness = it; refresh() }
                    SliderControl("对比度", contrast, 0.5f..1.8f) { contrast = it; refresh() }
                    SliderControl("饱和度", saturation, 0f..2f) { saturation = it; refresh() }
                    Text("调整结果实时预览。参数基于原图重新计算，避免反复处理造成画质累积损失。", color = UiColor.Gray, fontSize = 12.sp)
                }
                Page.COLLAGE -> ToolPage(
                    title = "拼图",
                    bitmap = preview,
                    onBack = { page = Page.HOME },
                    onApply = { page = Page.EDITOR }
                ) {
                    Text("拼图布局", fontWeight = FontWeight.SemiBold)
                    Text(if (second == null) "当前选择 1 张图片，可继续添加图片组成拼图。" else "已选择多张图片，自动生成等宽拼接预览。", color = UiColor.Gray, fontSize = 12.sp)
                    Button(onClick = { pickCollage.launch(arrayOf("image/*")) }) { Icon(Icons.Rounded.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("添加 / 更换图片") }
                    SliderControl("图片间距", collageGap, 0f..32f) { collageGap = it; preview = source?.let { first -> second?.let { other -> PhotoProcessor.collage(listOf(first, other), collageGap.toInt()) } ?: first } }
                    Text("支持 2–9 张图片横向拼接；后续可增加网格模板、画中画与长图拼接。", color = UiColor.Gray, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun HomePage(
    onPick: () -> Unit, onCrop: () -> Unit, onFilter: () -> Unit,
    onAdjust: () -> Unit, onCollage: () -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("ALLSENT", fontSize = 13.sp, letterSpacing = 3.sp, color = UiColor.Gray)
        Spacer(Modifier.height(8.dp))
        Text("让每一张照片
都有自己的表达。", fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = UiColor(0xFF222222))
        Spacer(Modifier.height(26.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).background(UiColor(0xFFECECE8), RoundedCornerShape(26.dp)).clickable { onPick() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(42.dp), tint = UiColor(0xFF555555))
                Spacer(Modifier.height(14.dp))
                Text("开始编辑", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("从相册选择一张照片", color = UiColor.Gray, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("快捷工具", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeTool("裁剪", Icons.Rounded.Crop, onCrop, Modifier.weight(1f))
            HomeTool("滤镜", Icons.Rounded.Palette, onFilter, Modifier.weight(1f))
            HomeTool("调色", Icons.Rounded.Tune, onAdjust, Modifier.weight(1f))
            HomeTool("拼图", Icons.Rounded.GridView, onCollage, Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))
        Text("本地处理 · 无需上传原图", color = UiColor.Gray, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun HomeTool(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    Column(modifier.background(UiColor.White, RoundedCornerShape(18.dp)).clickable { onClick() }.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(23.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EditorPage(
    bitmap: Bitmap?, onBack: () -> Unit, onSave: () -> Unit,
    onCrop: () -> Unit, onFilter: () -> Unit, onAdjust: () -> Unit,
    onCollage: () -> Unit, onReplace: () -> Unit
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "返回") }
            Text("图片编辑", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onSave) { Icon(Icons.Rounded.SaveAlt, null); Text("保存") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            EditorAction("裁剪", Icons.Rounded.Crop, onCrop)
            EditorAction("滤镜", Icons.Rounded.Palette, onFilter)
            EditorAction("调色", Icons.Rounded.Tune, onAdjust)
            EditorAction("拼图", Icons.Rounded.GridView, onCollage)
            EditorAction("换图", Icons.Rounded.ImageSearch, onReplace)
        }
    }
}

@Composable
private fun EditorAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp)
    }
}

@Composable
private fun ToolPage(title: String, bitmap: Bitmap?, onBack: () -> Unit, onApply: () -> Unit, controls: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "返回") }
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            TextButton(onClick = onApply) { Icon(Icons.Rounded.Check, null); Text("完成") }
        }
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 310.dp).padding(top = 18.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = controls)
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) UiColor(0xFFE7E7E2) else UiColor.White,
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.dp else 0.5.dp, if (selected) UiColor(0xFF333333) else UiColor(0xFFE6E6E2))
    ) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SliderControl(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(String.format("%.2f", value), fontSize = 12.sp, color = UiColor.Gray)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private object PhotoProcessor {
    fun crop(input: Bitmap, ratioName: String): Bitmap {
        val ratio = when (ratioName) {
            "1:1" -> 1f
            "4:3" -> 4f / 3f
            "3:4" -> 3f / 4f
            "16:9" -> 16f / 9f
            "9:16" -> 9f / 16f
            else -> 0f
        }
        if (ratio == 0f) return input
        val current = input.width.toFloat() / input.height
        val width: Int
        val height: Int
        if (current > ratio) { height = input.height; width = (height * ratio).toInt() }
        else { width = input.width; height = (width / ratio).toInt() }
        val left = (input.width - width) / 2
        val top = (input.height - height) / 2
        return Bitmap.createBitmap(input, left, top, max(1, width), max(1, height))
    }

    fun adjust(input: Bitmap, brightness: Float, contrast: Float, saturation: Float, preset: FilterPreset): Bitmap {
        val bmp = input.copy(Bitmap.Config.ARGB_8888, true)
        val sat = saturation * preset.saturation
        val c = contrast * preset.contrast
        val b = brightness * 255f
        val warm = preset.warmth * 255f
        val matrix = ColorMatrix().apply { setSaturation(sat) }
        val values = floatArrayOf(
            c, 0f, 0f, 0f, b + warm,
            0f, c, 0f, 0f, b,
            0f, 0f, c, 0f, b - warm,
            0f, 0f, 0f, 1f, 0f
        )
        matrix.postConcat(ColorMatrix(values))
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(input, 0f, 0f, paint)
        return bmp
    }

    fun collage(images: List<Bitmap>, gap: Int): Bitmap {
        val selected = images.take(9)
        val width = 1200
        val cellWidth = (width - gap * (selected.size + 1)) / selected.size
        val height = selected.maxOf { (it.height.toFloat() / it.width * cellWidth).toInt() }.coerceAtLeast(1) + gap * 2
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        selected.forEachIndexed { index, bitmap ->
            val left = gap + index * (cellWidth + gap)
            val dst = RectF(left.toFloat(), gap.toFloat(), (left + cellWidth).toFloat(), (height - gap).toFloat())
            val srcRatio = bitmap.width.toFloat() / bitmap.height
            val dstRatio = dst.width() / dst.height()
            val src = if (srcRatio > dstRatio) {
                val w = (bitmap.height * dstRatio).toInt()
                Rect((bitmap.width - w) / 2, 0, (bitmap.width + w) / 2, bitmap.height)
            } else {
                val h = (bitmap.width / dstRatio).toInt()
                Rect(0, (bitmap.height - h) / 2, bitmap.width, (bitmap.height + h) / 2)
            }
            canvas.drawBitmap(bitmap, src, dst, paint)
        }
        return out
    }

    fun save(context: android.content.Context, bitmap: Bitmap): Boolean = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Allsent_${System.currentTimeMillis()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Allsent")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) } ?: return false
        true
    }.getOrDefault(false)
}
