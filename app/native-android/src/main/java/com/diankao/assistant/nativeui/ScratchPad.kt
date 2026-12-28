package com.diankao.assistant.nativeui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONArray

private fun decodeSketch(value: JSONArray): List<List<Offset>> =
    (0 until value.length()).mapNotNull { i ->
        val stroke = value.optJSONArray(i) ?: return@mapNotNull null
        (0 until stroke.length()).mapNotNull { j ->
            val point = stroke.optJSONArray(j) ?: return@mapNotNull null
            val x = point.optDouble(0); val y = point.optDouble(1)
            if (x.isFinite() && y.isFinite()) Offset(x.toFloat().coerceIn(0f,1f), y.toFloat().coerceIn(0f,1f)) else null
        }.take(300).takeIf { it.isNotEmpty() }
    }.take(150)

private fun encodeSketch(strokes: List<List<Offset>>): JSONArray = JSONArray().apply {
    strokes.forEach { stroke -> put(JSONArray().apply {
        stroke.forEach { p -> put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
    }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScratchPadSheet(initial: JSONArray, title: String, readOnly: Boolean, onDismiss: () -> Unit, onSave: (JSONArray) -> Unit) {
    var strokes by remember { mutableStateOf(decodeSketch(initial)) }
    var current by remember { mutableStateOf(emptyList<Offset>()) }
    var undoStack by remember { mutableStateOf(emptyList<List<List<Offset>>>()) }
    var eraser by remember { mutableStateOf(false) }
    var clearConfirm by remember { mutableStateOf(false) }
    val latestSave by rememberUpdatedState(onSave)
    val scheme = MaterialTheme.colorScheme
    fun commit(value: List<List<Offset>>, previous: List<List<Offset>> = strokes) {
        if (previous == value) return
        undoStack = (undoStack + listOf(previous)).takeLast(20)
        strokes = value
        latestSave(encodeSketch(value))
    }
    fun undo() {
        val previous=undoStack.lastOrNull()
        if(previous!=null){undoStack=undoStack.dropLast(1);strokes=previous}
        else if(strokes.isNotEmpty())strokes=strokes.dropLast(1)
        latestSave(encodeSketch(strokes))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = scheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(if(readOnly)"交卷后的手写草稿 · 仅查看" else "手指列算式 · 每题草稿单独保存在本机", fontSize = 12.sp, color = scheme.onSurfaceVariant)
                }
                IconButton(onDismiss) { Icon(Icons.Outlined.Close, "关闭草稿") }
            }
            if(!readOnly)Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                GlassSegmentedTabs(listOf("画笔", "橡皮"), if (eraser) 1 else 0, { eraser = it == 1 }, Modifier.weight(1f))
                TextButton({ undo() }, enabled = strokes.isNotEmpty()||undoStack.isNotEmpty()) { Text("撤销") }
                TextButton({ clearConfirm = true }, enabled = strokes.isNotEmpty()) { Text("清空") }
            }
            if(!readOnly&&strokes.size>=150)Text("草稿已满，请使用橡皮或清空后继续。",fontSize=12.sp,color=scheme.error)
            Canvas(Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceVariant.copy(alpha=.45f)).pointerInput(eraser,readOnly) {
                    if(readOnly)return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun normalized(p: Offset) = Offset((p.x / size.width.coerceAtLeast(1)).coerceIn(0f,1f),
                            (p.y / size.height.coerceAtLeast(1)).coerceIn(0f,1f))
                        fun erase(p: Offset) {
                            strokes = strokes.filterNot { line -> line.any { (it-p).getDistance() < .045f } }
                        }
                        val before = strokes
                        val start = normalized(down.position)
                        if (eraser) erase(start) else if (strokes.size<150) current = listOf(start)
                        down.consume()
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val pos = normalized(change.position)
                            if (eraser) erase(pos) else if (current.isNotEmpty() && current.size < 300 &&
                                (current.last()-pos).getDistance() > .002f) current = current + pos
                            change.consume()
                        } while (change.pressed)
                        if (eraser) { commit(strokes,before) }
                        else if (current.isNotEmpty()) commit(strokes + listOf(current))
                        current = emptyList()
                    }
                }) {
                val spacing = 24.dp.toPx()
                var x = spacing
                while (x < size.width) { drawLine(scheme.outlineVariant.copy(alpha=.30f),Offset(x,0f),Offset(x,size.height),.6.dp.toPx()); x += spacing }
                var y = spacing
                while (y < size.height) { drawLine(scheme.outlineVariant.copy(alpha=.30f),Offset(0f,y),Offset(size.width,y),.6.dp.toPx()); y += spacing }
                (strokes + listOf(current)).forEach { line ->
                    val points = line.map { Offset(it.x*size.width,it.y*size.height) }
                    if (points.size == 1) drawCircle(scheme.onSurface, 1.7.dp.toPx(),points.first())
                    else points.zipWithNext().forEach { (a,b) -> drawLine(scheme.onSurface,a,b,2.2.dp.toPx(),StrokeCap.Round) }
                }
            }
            InkButton(if(readOnly)"返回解析" else "返回作答",Modifier.fillMaxWidth(),action=onDismiss)
            Spacer(Modifier.height(12.dp))
        }
    }
    if (clearConfirm) AlertDialog(onDismissRequest={clearConfirm=false},title={Text("清空本题草稿？")},
        text={Text("只清除本题的手写内容，不影响答案和其他题目。")},
        confirmButton={TextButton({commit(emptyList());clearConfirm=false}){Text("清空")}},
        dismissButton={TextButton({clearConfirm=false}){Text("取消")}})
}
