package com.allsent.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException

/** Save an edited bitmap to the user's Pictures/ALLSENT gallery folder. */
fun exportBitmapToGallery(context: Context, bitmap: Bitmap, prefix: String): Uri {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "allsent_${prefix}_${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ALLSENT")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("无法创建相册文件")
    try {
        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("无法写入相册文件")
        stream.use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("图片编码失败")
        }
        val complete = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
        context.contentResolver.update(uri, complete, null, null)
        return uri
    } catch (error: Exception) {
        context.contentResolver.delete(uri, null, null)
        throw error
    }
}
