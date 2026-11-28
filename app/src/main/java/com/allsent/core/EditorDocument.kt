package com.allsent.core

import android.net.Uri

/** 非破坏性编辑文档：原图地址不变，工具参数作为可撤销状态保存。 */
data class EditorDocument(val source: Uri, val crop: CropParameters = CropParameters(), val adjustments: AdjustmentParameters = AdjustmentParameters(), val filter: FilterParameters = FilterParameters())
data class CropParameters(val aspectRatio: Float? = null, val rotationDegrees: Int = 0, val flipHorizontal: Boolean = false, val flipVertical: Boolean = false)
data class AdjustmentParameters(val exposure: Float = 0f, val brightness: Float = 0f, val contrast: Float = 0f, val saturation: Float = 0f, val temperature: Float = 0f, val tint: Float = 0f)
data class FilterParameters(val presetId: String = "original", val intensity: Float = 1f)

/** 有界历史栈，避免编辑历史无限增长。 */
class EditHistory<T>(initial: T, private val limit: Int = 60) {
    private val undoItems = ArrayDeque<T>().apply { addLast(initial) }
    private val redoItems = ArrayDeque<T>()
    val current: T get() = undoItems.last()
    val canUndo: Boolean get() = undoItems.size > 1
    val canRedo: Boolean get() = redoItems.isNotEmpty()
    fun push(value: T) { if (value == current) return; undoItems.addLast(value); while (undoItems.size > limit) undoItems.removeFirst(); redoItems.clear() }
    fun undo(): T { if (canUndo) redoItems.addLast(undoItems.removeLast()); return current }
    fun redo(): T { if (canRedo) undoItems.addLast(redoItems.removeLast()); return current }
}
