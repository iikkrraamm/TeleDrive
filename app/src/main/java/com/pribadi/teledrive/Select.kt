package com.pribadi.teledrive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val Entry.id get() = parts.first().msgId + store * 10_000_000_000_000L

class Selection {
    var ids by mutableStateOf(setOf<Long>())
    val active get() = ids.isNotEmpty()
    fun toggle(id: Long) { ids = if (id in ids) ids - id else ids + id }
}

val LocalSelection = staticCompositionLocalOf { Selection() }

interface ScrollAdapter {
    fun itemAt(pos: Offset): Int?
    fun scrollBy(px: Float)
}

fun LazyListState.adapter() = object : ScrollAdapter {
    override fun itemAt(pos: Offset): Int? {
        val y = pos.y + layoutInfo.viewportStartOffset
        return layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }?.index
    }
    override fun scrollBy(px: Float) { dispatchRawDelta(px) }
}

fun LazyGridState.adapter() = object : ScrollAdapter {
    override fun itemAt(pos: Offset): Int? {
        val y = pos.y + layoutInfo.viewportStartOffset
        return layoutInfo.visibleItemsInfo.firstOrNull {
            pos.x >= it.offset.x && pos.x < it.offset.x + it.size.width && y >= it.offset.y && y < it.offset.y + it.size.height
        }?.index
    }
    override fun scrollBy(px: Float) { dispatchRawDelta(px) }
}

// Mode pilih: geser dengan 2 jari untuk memilih/membatalkan rentang, 1 jari tetap scroll
fun Modifier.twoFingerSelect(scroll: ScrollAdapter, files: List<Entry>, offset: Int, sel: Selection): Modifier = composed {
    val items by rememberUpdatedState(files)
    val skip by rememberUpdatedState(offset)
    val haptic = LocalHapticFeedback.current
    var finger by remember { mutableStateOf<Offset?>(null) }
    var height by remember { mutableIntStateOf(0) }
    var anchor by remember { mutableIntStateOf(-1) }
    var base by remember { mutableStateOf(setOf<Long>()) }

    fun update(pos: Offset) {
        val i = (scroll.itemAt(pos) ?: return) - skip
        if (i !in items.indices) return
        if (anchor !in items.indices) { anchor = i; base = sel.ids }
        val range = items.subList(minOf(anchor, i), maxOf(anchor, i) + 1).map { it.id }.toSet()
        val next = if (items[anchor].id in base) base - range else base + range
        if (next != sel.ids) { sel.ids = next; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    // Gulir otomatis saat jari berada di tepi atas/bawah
    LaunchedEffect(finger != null) {
        while (finger != null) {
            withFrameNanos { }
            val p = finger ?: break
            val edge = height * 0.12f
            val step = if (p.y < edge) -18f else if (p.y > height - edge) 18f else 0f
            if (step != 0f) { scroll.scrollBy(step); update(p) }
        }
    }

    pointerInput(sel) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var two = false
            height = size.height
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.filter { it.pressed }
                if (down.size >= 2 && sel.active) two = true
                if (two) {
                    if (down.size >= 2) {
                        val p = Offset(down.map { it.position.x }.average().toFloat(), down.map { it.position.y }.average().toFloat())
                        finger = p
                        update(p)
                    } else finger = null
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
            finger = null
            anchor = -1
        }
    }
}

@Composable
fun SelectionBar(sel: Selection, shown: List<Entry>, onMove: () -> Unit, onDelete: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { sel.ids = emptySet() }) { Icon(Icons.Default.Close, "Batal pilih") }
                Text("${sel.ids.size} dipilih", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { sel.ids = shown.map { it.id }.toSet() }) { Text("Pilih semua") }
            }
            Text("Geser dengan 2 jari untuk memilih cepat", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onMove, Modifier.weight(1f)) { Text("Pindahkan") }
                OutlinedButton(onClick = onDelete, Modifier.weight(1f)) { Text("Hapus") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSheet(
    title: String, action: String, files: List<Entry>, start: String,
    onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    var at by remember { mutableStateOf(start) }
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val prefix = if (at.isEmpty()) "" else "$at/"
    val subs = files.map { it.folder }.filter { it != at && it.startsWith(prefix) }
        .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.fillMaxHeight(0.8f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (at.isNotEmpty()) IconButton(onClick = { at = at.substringBeforeLast('/', "") }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Naik")
                }
                Text("Drive" + if (at.isEmpty()) "" else " › " + at.replace("/", " › "), Modifier.weight(1f).padding(vertical = 12.dp))
                TextButton(onClick = { creating = !creating }) { Text("+ Folder baru") }
            }
            if (creating) Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(name, { name = it.replace("/", "") }, Modifier.weight(1f), singleLine = true, label = { Text("Nama folder") })
                TextButton(enabled = name.isNotBlank(), onClick = { at = prefix + name.trim(); name = ""; creating = false }) { Text("Buat") }
            }
            LazyColumn(Modifier.weight(1f)) {
                if (subs.isEmpty()) item { Text("Belum ada subfolder", Modifier.padding(16.dp)) }
                items(subs) { s ->
                    Row(Modifier.fillMaxWidth().clickable { at = prefix + s }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FolderGlyph(MaterialTheme.colorScheme.primary, Modifier.size(28.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(s, Modifier.weight(1f))
                        Text("›")
                    }
                }
            }
            Button(onClick = { onConfirm(at) }, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(52.dp)) { Text(action) }
        }
    }
}

// Tarik ke bawah dengan 2 jari saat daftar di paling atas. Tidak mengambil sentuhan 1 jari (scroll tetap jalan)
fun Modifier.pullToSecret(enabled: Boolean, atTop: () -> Boolean, onPull: () -> Unit, blocked: () -> Boolean): Modifier = composed {
    val threshold = with(LocalDensity.current) { 150.dp.toPx() }
    val topS = rememberUpdatedState(atTop)
    val pullS = rememberUpdatedState(onPull)
    val blockS = rememberUpdatedState(blocked)
    val enabledS = rememberUpdatedState(enabled)
    pointerInput(threshold) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var prev: Float? = null
            var total = 0f
            var fired = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                if (pressed.size < 2) { prev = null; total = 0f; continue }
                val y = pressed.map { it.position.y }.average().toFloat()
                val p = prev
                if (p != null && enabledS.value && topS.value.invoke() && !blockS.value.invoke()) total += y - p
                else total = 0f
                prev = y
                if (!fired && total > threshold) { fired = true; pullS.value.invoke() }
            }
        }
    }
}
