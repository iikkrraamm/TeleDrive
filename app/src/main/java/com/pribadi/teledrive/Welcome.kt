package com.pribadi.teledrive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

private fun strength(p: String): Float {
    if (p.isEmpty()) return 0f
    val kinds = listOf(p.any { it.isLowerCase() }, p.any { it.isUpperCase() }, p.any { it.isDigit() }, p.any { !it.isLetterOrDigit() }).count { it }
    return (minOf(p.length, 16) / 16f * 0.6f + kinds / 4f * 0.4f).coerceIn(0f, 1f)
}

// Muncul bertahap: memudar sambil naik, dengan jeda sesuai urutan
@Composable
private fun Reveal(show: Boolean, index: Int, content: @Composable () -> Unit) {
    val a by animateFloatAsState(if (show) 1f else 0f, tween(450, delayMillis = index * 90, easing = FastOutSlowInEasing), label = "reveal")
    Box(Modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 36.dp.toPx() }) { content() }
}

@Composable
fun PasswordScreen(pad: PaddingValues, busy: Boolean, onSubmit: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var pass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    val score = strength(pass)
    val bar by animateFloatAsState(score, spring(stiffness = 300f), label = "bar")
    val barColor by animateColorAsState(
        if (score < 0.4f) scheme.error else if (score < 0.7f) Color(0xFFE0A030) else Color(0xFF3E9B5F), tween(300), label = "barColor",
    )
    val heroScale by animateFloatAsState(if (show) 1f else 0.5f, spring(dampingRatio = 0.5f, stiffness = 260f), label = "hero")
    val pulse = if (busy) {
        rememberInfiniteTransition(label = "pulse").animateFloat(1f, 1.1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "pulseV").value
    } else 1f
    val mismatch = again.isNotEmpty() && again != pass
    val ok = pass.length >= 10 && pass == again

    Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(84.dp).graphicsLayer { val s = heroScale * pulse; scaleX = s; scaleY = s }
                .clip(CircleShape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Lock, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(40.dp)) }
        Spacer(Modifier.height(24.dp))
        Reveal(show, 1) { Text("Kata sandi enkripsi", style = MaterialTheme.typography.headlineMedium) }
        Spacer(Modifier.height(8.dp))
        Reveal(show, 2) {
            Text(
                "Minimal 10 karakter. Kata sandi ini mengunci semua file Anda. Jika lupa, file tidak bisa dipulihkan. " +
                    "Jika sudah pernah dibuat, masukkan yang sama.",
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
        Reveal(show, 3) {
            OutlinedTextField(
                pass, { pass = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                label = { Text("Kata sandi") }, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Reveal(show, 4) {
            Column {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(bar).fillMaxHeight().clip(CircleShape).background(barColor))
                }
                Text(
                    if (pass.isEmpty()) "Gunakan huruf besar, angka, dan simbol agar lebih kuat"
                    else if (score < 0.4f) "Lemah" else if (score < 0.7f) "Sedang" else "Kuat",
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall,
                    color = if (pass.isEmpty()) scheme.onSurfaceVariant else barColor,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Reveal(show, 5) {
            OutlinedTextField(
                again, { again = it }, Modifier.fillMaxWidth(), enabled = !busy, singleLine = true, isError = mismatch,
                label = { Text("Ulangi kata sandi") }, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp),
            )
        }
        AnimatedVisibility(mismatch) {
            Text("Kata sandi tidak sama", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = scheme.error)
        }
        Spacer(Modifier.height(24.dp))
        Reveal(show, 6) {
            Button(
                onClick = { onSubmit(pass) }, enabled = ok && !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            ) {
                AnimatedContent(busy, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) }, label = "btn") { b ->
                    if (b) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = scheme.onPrimary)
                        Spacer(Modifier.width(12.dp))
                        Text("Menyiapkan enkripsi…")
                    } else Text("Lanjut")
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
