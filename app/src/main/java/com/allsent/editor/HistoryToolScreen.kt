package com.allsent.editor

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class HistoryImage(val uri: Uri, val name: String, val dateAdded: Long)

@Composable
fun HistoryToolScreen(onBack: () -> Unit, onOpen: (Uri) -> Unit) {
    val context = LocalContext.current
    var images by remember { mutableStateOf<List<HistoryImage>>(emptyList()) }
    var selected by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(true) }

    suspend fun loadHistory() {
        refreshing = true
        val result = withContext(Dispatchers.IO) {
            val found = mutableListOf<HistoryImage>()
            val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATE_ADDED)
            val selection = "${MediaStore.Images.Media.RELATIVE_PATH} = ?"
            val args = arrayOf("Pictures/ALLSENT/")
            context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, args, "${MediaStore.Images.Media.DATE_ADDED} DESC")?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idIndex))
                    found += HistoryImage(uri, cursor.getString(nameIndex) ?: "ALLSENT", cursor.getLong(dateIndex))
                }
            }
            found
        }
        images = result
        if (selected != null && result.none { it.uri == selected }) selected = null
        refreshing = false
    }
    LaunchedEffect(Unit) {
        try {
            loadHistory()
        } catch (e: Exception) {
            error = e.message ?: "读取历史作品失败"
            refreshing = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF5F5F7)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, null) }
            Text("历史作品", fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { selected?.let(onOpen) }, enabled = selected != null) { Text("打开") }
        }
        when {
            refreshing -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            images.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Image, null, tint = Color.Gray, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("还没有已导出的作品", color = Color.DarkGray)
                    Text("完成裁剪、滤镜、调色或拼图后，作品会保存在这里", color = Color.Gray, fontSize = 11.sp)
                }
            }
            else -> LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f).padding(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(images, key = { it.uri.toString() }) { item ->
                    Column(Modifier.background(if (selected == item.uri) Color(0xFFE8E4FF) else Color.White, RoundedCornerShape(10.dp)).clickable { selected = item.uri }.padding(5.dp)) {
                        AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, update = { it.setImageURI(item.uri) }, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(item.name, color = Color.DarkGray, fontSize = 9.sp, maxLines = 1, modifier = Modifier.padding(3.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(onClick = {
                                runCatching { context.contentResolver.delete(item.uri, null, null) }
                                    .onSuccess { images = images.filterNot { it.uri == item.uri }; if (selected == item.uri) selected = null }
                                    .onFailure { error = it.message ?: "删除失败" }
                            }, modifier = Modifier.size(30.dp)) { Icon(Icons.Outlined.DeleteOutline, "删除作品", tint = Color.Gray, modifier = Modifier.size(17.dp)) }
                        }
                    }
                }
            }
        }
        error?.let { Text(it, color = Color(0xFFB3261E), modifier = Modifier.padding(12.dp)) }
    }
}
