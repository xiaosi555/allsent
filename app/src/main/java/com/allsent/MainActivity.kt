package com.allsent

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.widget.ImageView
import android.view.ViewGroup
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.allsent.editor.CropToolScreen
import com.allsent.editor.ImageAdjustToolScreen
import com.allsent.editor.CollageToolScreen
import com.allsent.editor.TextStickerToolScreen
import com.allsent.editor.LayerToolScreen
import com.allsent.editor.HistoryToolScreen
import com.allsent.editor.FrameToolScreen

private val Ink = Color(0xFF202124)
private val Muted = Color(0xFF777B82)
private val Canvas = Color(0xFFF6F7F8)
private val Accent = Color(0xFF6758E8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AllsentApp() }
    }
}

private data class ToolEntry(val title: String, val subtitle: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val route: String)
private val entries = listOf(
    ToolEntry("裁剪", "比例、旋转、翻转", Icons.Outlined.Crop, "crop"),
    ToolEntry("滤镜", "胶片与相机色彩", Icons.Outlined.FilterVintage, "filter"),
    ToolEntry("调色", "光线、颜色与细节", Icons.Outlined.Tune, "color"),
    ToolEntry("拼图", "模板与长图拼接", Icons.Outlined.Dashboard, "collage"),
    ToolEntry("边框背景", "留白、圆角与底色", Icons.Outlined.CropFree, "frame"),
    ToolEntry("AI 修图", "智能修复与创作", Icons.Outlined.AutoAwesome, "ai"),
    ToolEntry("人像美化", "面部、妆容与身形", Icons.Outlined.Face, "beauty"),
    ToolEntry("文字贴纸", "文字、贴纸与涂鸦", Icons.Outlined.TextFields, "decorate"),
    ToolEntry("图层", "图片叠加与混合", Icons.Outlined.Layers, "layers"),
    ToolEntry("RAW 冲洗", "专业照片处理", Icons.Outlined.Camera, "raw"),
    ToolEntry("历史作品", "草稿与编辑记录", Icons.Outlined.History, "history")
)

@Composable
private fun AllsentApp() {
    val nav = rememberNavController()
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var undoStack by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<Uri>>(emptyList()) }
    fun finishEdit(route: String, uri: Uri) {
        selectedImage?.let { undoStack = undoStack + it }
        redoStack = emptyList()
        selectedImage = uri
        nav.navigate("editor") { popUpTo(route) { inclusive = true } }
    }
    fun undoImage() {
        val previous = undoStack.lastOrNull() ?: return
        selectedImage?.let { redoStack = redoStack + it }
        selectedImage = previous
        undoStack = undoStack.dropLast(1)
    }
    fun redoImage() {
        val next = redoStack.lastOrNull() ?: return
        selectedImage?.let { undoStack = undoStack + it }
        selectedImage = next
        redoStack = redoStack.dropLast(1)
    }
    var pendingTool by remember { mutableStateOf<String?>(null) }
    var collageImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> collageImages = (collageImages + uris).distinct() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImage = uri
            undoStack = emptyList()
            redoStack = emptyList()
            val destination = pendingTool ?: "editor"
            pendingTool = null
            nav.navigate(destination) { launchSingleTop = true }
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Accent, onPrimary = Color.White, background = Canvas, surface = Color.White
    )) {
        NavHost(navController = nav, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    onPick = { picker.launch("image/*") },
                    onTool = { route -> nav.navigate(route) }
                )
            }
            composable("editor") {
                EditorLanding(selectedImage, onBack = { nav.popBackStack() }, onPick = { picker.launch("image/*") }, onTool = { route -> nav.navigate(route) }, onUndo = { undoImage() }, onRedo = { redoImage() }, canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
            }
            composable("crop") {
                CropToolScreen(selectedImage, onBack = { nav.popBackStack() }, onPick = { pendingTool = "crop"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("crop", uri) })
            }
            composable("filter") { ImageAdjustToolScreen(selectedImage, mode = "filter", onBack = { nav.popBackStack() }, onPick = { pendingTool = "filter"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("filter", uri) }) }
            composable("color") { ImageAdjustToolScreen(selectedImage, mode = "color", onBack = { nav.popBackStack() }, onPick = { pendingTool = "color"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("color", uri) }) }
            composable("collage") { CollageToolScreen(collageImages, onBack = { nav.popBackStack() }, onPick = { multiPicker.launch(arrayOf("image/*")) }, onApplied = { uri -> finishEdit("collage", uri) }) }
            composable("frame") { FrameToolScreen(selectedImage, onBack = { nav.popBackStack() }, onPick = { pendingTool = "frame"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("frame", uri) }) }
            composable("decorate") { TextStickerToolScreen(selectedImage, onBack = { nav.popBackStack() }, onPick = { pendingTool = "decorate"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("decorate", uri) }) }
            composable("layers") { LayerToolScreen(selectedImage, onBack = { nav.popBackStack() }, onPick = { pendingTool = "layers"; picker.launch("image/*") }, onApplied = { uri -> finishEdit("layers", uri) }) }
            composable("history") { HistoryToolScreen(onBack = { nav.popBackStack() }, onOpen = { uri -> selectedImage = uri; undoStack = emptyList(); redoStack = emptyList(); nav.navigate("editor") }) }
            composable("{tool}", arguments = listOf(navArgument("tool") { type = NavType.StringType })) { backStack ->
                val route = backStack.arguments?.getString("tool").orEmpty()
                ToolLanding(route, onBack = { nav.popBackStack() }, onPick = { picker.launch("image/*") })
            }
        }
    }
}

@Composable
private fun HomeScreen(onPick: () -> Unit, onTool: (String) -> Unit) {
    Scaffold(containerColor = Canvas) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ALLSENT", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Text("让每一张照片，都有自己的表达", color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = { onTool("history") }) { Icon(Icons.Outlined.History, "历史作品", tint = Ink) }
            }
            Spacer(Modifier.height(24.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().height(142.dp).clickable(onClick = onPick),
                shape = RoundedCornerShape(22.dp), color = Ink
            ) {
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AddPhotoAlternate, null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("开始创作", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("从相册选择照片，进入编辑", color = Color(0xFFCACAD1), fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ArrowForward, null, tint = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
            Text("照片工具", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries) { entry ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(82.dp).clickable { onTool(entry.route) },
                        shape = RoundedCornerShape(16.dp), color = Color.White
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(12.dp), color = Accent.copy(alpha = .10f), modifier = Modifier.size(42.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(entry.icon, null, tint = Accent, modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(entry.title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(entry.subtitle, color = Muted, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                        }
                    }
                }
            }
            Text("本地编辑优先 · AI 服务按需配置", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp))
        }
    }
}

@Composable
private fun EditorLanding(image: Uri?, onBack: () -> Unit, onPick: () -> Unit, onTool: (String) -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, canUndo: Boolean, canRedo: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var bitmap by remember(image) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var scale by remember(image) { mutableFloatStateOf(1f) }
    var offsetX by remember(image) { mutableFloatStateOf(0f) }
    var offsetY by remember(image) { mutableFloatStateOf(0f) }
    LaunchedEffect(image) {
        bitmap = withContext(Dispatchers.IO) {
            image?.let { uri -> context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it) } }
        }
    }
    val transformState = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        offsetX += pan.x
        offsetY += pan.y
    }
    val actions = listOf(
        Triple("裁剪", "crop", Icons.Outlined.Crop),
        Triple("滤镜", "filter", Icons.Outlined.FilterVintage),
        Triple("调色", "color", Icons.Outlined.Tune),
        Triple("拼图", "collage", Icons.Outlined.Dashboard),
        Triple("边框", "frame", Icons.Outlined.CropFree),
        Triple("文字", "decorate", Icons.Outlined.TextFields),
        Triple("图层", "layers", Icons.Outlined.Layers)
    )
    Column(Modifier.fillMaxSize().background(Color(0xFF17181B)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            Text("照片编辑", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onUndo, enabled = canUndo) { Text("撤销", color = if (canUndo) Color.White else Color.Gray) }
            TextButton(onClick = onRedo, enabled = canRedo) { Text("重做", color = if (canRedo) Color.White else Color.Gray) }
            TextButton(onClick = onPick) { Text("换图", color = Color.White) }
            TextButton(onClick = { scale = 1f; offsetX = 0f; offsetY = 0f }) { Text("重置", color = Color.White) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
            val current = bitmap
            if (current != null) {
                Image(
                    bitmap = current.asImageBitmap(),
                    contentDescription = "正在编辑的照片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offsetX, translationY = offsetY)
                        .transformable(transformState)
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (image == null) "请选择一张照片开始编辑" else "正在读取照片…", color = Color.White)
                    if (image == null) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onPick) { Icon(Icons.Outlined.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("选择照片") }
                    }
                }
            }
        }
        Text("双指缩放 · 拖动查看", color = Color.LightGray, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 5.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(Color(0xFF222328)).padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            actions.forEach { (label, route, icon) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onTool(route) }.padding(horizontal = 5.dp)) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(label, color = Color.White, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolLanding(route: String, onBack: () -> Unit, onPick: () -> Unit) {
    val item = entries.firstOrNull { it.route == route }
    Column(Modifier.fillMaxSize().background(Canvas).statusBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, "返回", tint = Ink) }
            Text(item?.title ?: "工具", color = Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(item?.subtitle ?: "照片工具", color = Muted)
        Spacer(Modifier.height(18.dp))
        Text("此功能尚未迁移完成", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("当前先建立完整入口与工程结构。对应的图像处理算法、参数面板和保存流程会逐项实现，不以入口页面代替实际功能。", color = Muted, fontSize = 13.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPick) { Icon(Icons.Outlined.AddPhotoAlternate, null); Spacer(Modifier.width(8.dp)); Text("选择照片") }
    }
}
