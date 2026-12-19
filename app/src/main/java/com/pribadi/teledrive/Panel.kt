package com.pribadi.teledrive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Stable
class SidePanelState {
    val progress = Animatable(0f)
    val isOpen by derivedStateOf { progress.targetValue > 0.5f }
    val visible by derivedStateOf { progress.value > 0.005f }
    suspend fun open() { progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 380f)) }
    suspend fun close() { progress.animateTo(0f, tween(260, easing = FastOutSlowInEasing)) }
}

// Panel di belakang; konten utama menjadi kartu yang bergeser, mengecil, dan membulat
@Composable
fun SidePanel(
    state: SidePanelState, enabled: Boolean, modifier: Modifier = Modifier,
    panel: @Composable (progress: () -> Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val panelBg = if (dark) Color(0xFF1B1B1A) else MaterialTheme.colorScheme.surfaceVariant
    BackHandler(enabled = state.isOpen) { scope.launch { state.close() } }

    BoxWithConstraints(
        modifier.fillMaxSize().background(panelBg)
            // ketuk area kosong di panel (di luar menu) untuk menutup
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = state.isOpen) { scope.launch { state.close() } },
    ) {
        val panelW = maxWidth * 0.78f
        val panelPx = with(LocalDensity.current) { panelW.toPx() }
        val dragState = rememberDraggableState { dx ->
            scope.launch { state.progress.snapTo((state.progress.value + dx / panelPx).coerceIn(0f, 1f)) }
        }
        val onStop: suspend (Float) -> Unit = { v ->
            if (v > 900f || (v > -900f && state.progress.value > 0.5f)) state.open() else state.close()
        }

        Box(Modifier.fillMaxHeight().width(panelW).safeDrawingPadding()) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { panel { state.progress.value } }
        }

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = state.progress.value
                translationX = p * panelPx
                val s = 1f - 0.08f * p
                scaleX = s; scaleY = s
                shape = RoundedCornerShape((30f * p).dp)
                clip = true
                shadowElevation = 20f * p
            }.background(MaterialTheme.colorScheme.background)
                .draggable(dragState, Orientation.Horizontal, enabled = enabled, onDragStopped = { onStop(it) }),
        ) {
            content()
            if (state.visible) Box(
                Modifier.fillMaxSize()
                    .draggable(dragState, Orientation.Horizontal, onDragStopped = { onStop(it) })
                    .clickable(remember { MutableInteractionSource() }, null) { scope.launch { state.close() } },
            )
        }
    }
}

@Composable
private fun Stagger(progress: () -> Float, index: Int, content: @Composable () -> Unit) {
    Box(Modifier.graphicsLayer {
        val t = (progress() * 1.5f - index * 0.12f).coerceIn(0f, 1f)
        alpha = t
        translationX = (1f - t) * -60f
    }) { content() }
}

@Composable
private fun PanelItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun ThemePicker(mode: String, onMode: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.surface).padding(4.dp)) {
        listOf("system" to "Sistem", "light" to "Terang", "dark" to "Gelap").forEach { (key, label) ->
            val selected = mode == key
            val bg by animateColorAsState(if (selected) scheme.primary else Color.Transparent, tween(200), label = "chipBg")
            val fg by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurface, tween(200), label = "chipFg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(bg).clickable { onMode(key) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = fg, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
fun PanelContent(
    progress: () -> Float, fileCount: Int, totalBytes: Long, mode: String,
    onMode: (String) -> Unit, onSettings: () -> Unit, onAbout: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Stagger(progress, 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), null, Modifier.size(52.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("TeleDrive", style = MaterialTheme.typography.headlineMedium)
                    Text("Penyimpanan pribadi", color = scheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Stagger(progress, 1) {
            Surface(color = scheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("Tersimpan", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Text(formatSize(totalBytes), style = MaterialTheme.typography.titleLarge)
                    Text("$fileCount file · terenkripsi", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Stagger(progress, 2) { PanelItem(Icons.Default.Settings, "Pengaturan", onSettings) }
        Stagger(progress, 3) { PanelItem(Icons.Default.Info, "Tentang", onAbout) }
        Spacer(Modifier.weight(1f))
        Stagger(progress, 4) {
            Column {
                Text("Tampilan", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                ThemePicker(mode, onMode)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
