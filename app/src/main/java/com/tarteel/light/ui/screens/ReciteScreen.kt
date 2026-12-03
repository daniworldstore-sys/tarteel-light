package com.tarteel.light.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tarteel.light.data.speech.LiveRecitation
import com.tarteel.light.data.speech.ReciteFrame
import com.tarteel.light.ui.ReciteViewModel
import kotlinx.coroutines.delay

@Composable
fun ReciteScreen(
    name: String, surahNumber: Int, startAyah: Int, vm: ReciteViewModel, autoResume: Boolean,
    onBack: () -> Unit, onPosition: (Int) -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val frame by vm.frame.collectAsState()
    val listening by vm.listening.collectAsState()
    val finishing by vm.finishing.collectAsState()
    val micReady by vm.micReady.collectAsState()
    val error by vm.error.collectAsState()
    var hidden by rememberSaveable(surahNumber, startAyah) { mutableStateOf(false) }
    val indices = remember(vm) { vm.words.indices.groupBy { vm.words[it].ayah } }
    val addedByAyah = remember(frame.additions, vm) {
        frame.additions.groupingBy { vm.words[it].ayah }.eachCount()
    }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (startAyah - 1).coerceIn(0, (vm.verses.size - 1).coerceAtLeast(0)))
    val requestMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) vm.permissionDenied()
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vm.start()
    }

    DisposableEffect(vm, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) vm.cancel()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); vm.cancel() }
    }
    var resumedSearch by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoResume) {
        if (autoResume && !resumedSearch) {
            resumedSearch = true
            delay(300) // release the search recognizer before opening a new microphone segment
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            ) vm.start()
        }
    }
    LaunchedEffect(frame.ayah) {
        onPosition(frame.ayah)
        val target = frame.ayah - 1
        if (target >= 0 && target < vm.verses.size && list.layoutInfo.visibleItemsInfo.none { it.index == target }) {
            list.scrollToItem(target)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.cancel(); onBack() }) { Text("رجوع") }
            OutlinedButton(onClick = { hidden = !hidden }) { Text(if (hidden) "إظهار الآيات" else "إخفاء الآيات") }
        }
        Text("سورة $name", style = MaterialTheme.typography.titleLarge)
        LazyColumn(Modifier.weight(1f), state = list) {
            items(vm.verses, key = { it.number }) { verse ->
                MarkedAyah(verse.text, verse.number, indices[verse.number].orEmpty(), frame, hidden)
                val added = addedByAyah[verse.number] ?: 0
                if (added > 0) Text("كلمات زائدة: $added", color = MaterialTheme.colorScheme.error)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text(
            when {
                finishing -> "في انتظار آخر الكلمات…"
                listening && micReady -> "الميكروفون يعمل • الآية ${frame.ayah}"
                listening -> "بجهّز الميكروفون…"
                frame.complete -> "وصلت إلى نهاية السورة"
                else -> "جاهز للتسميع • الآية ${frame.ayah}"
            }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                enabled = !finishing,
                onClick = {
                    when {
                        frame.complete -> vm.restart(startAyah)
                        listening -> vm.stop()
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> vm.start()
                        else -> requestMic.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            ) { Text(if (listening) "إنهاء التسميع" else if (frame.complete) "إعادة التسميع" else "ابدأ التسميع") }
        }
        Text("المطابقة آلية للكلمات وليست حكمًا على التجويد.", style = MaterialTheme.typography.bodySmall)
    }
}

private val followedGreen = Color(0xFF17804F)

@Composable
private fun MarkedAyah(text: String, number: Int, indices: List<Int>, frame: ReciteFrame, hidden: Boolean) {
    val red = MaterialTheme.colorScheme.error
    val green = if (MaterialTheme.colorScheme.background.luminanceSafe() < 0.3f) Color(0xFF7ADBA1) else followedGreen
    val underline = mutableListOf<IntRange>()
    val tokens = remember(text) { LiveRecitation.quranTokens(text) }
    val spokenWords = mutableListOf<String>()
    val rendered = buildAnnotatedString {
        // Keep each word and verse marker in the same position when toggling visibility.
        // The accessibility label below exposes only revealed words in memorization mode.
        append(text)
        var previousEnd = 0
        for ((wordIndex, match) in tokens.withIndex()) {
            if (hidden && previousEnd < match.range.first) {
                addStyle(SpanStyle(color = Color.Transparent), previousEnd, match.range.first)
            }
            previousEnd = match.range.last + 1
            val global = indices.getOrNull(wordIndex)
            val mark = global?.let(frame.marks::get)
            val followed = global != null && global < frame.cursor
            val color = when {
                mark != null -> red
                followed -> green
                hidden -> Color.Transparent
                else -> null
            }
            if (hidden && (mark != null || followed)) spokenWords.add(match.display)
            if (color != null) addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
            if (mark != null && !mark.fixed) underline.add(match.range)
        }
        if (hidden && previousEnd < text.length) addStyle(SpanStyle(color = Color.Transparent), previousEnd, text.length)
        append("  ﴿$number﴾")
    }
    val semanticModifier = if (hidden) Modifier.clearAndSetSemantics {
        contentDescription = (spokenWords + "آية $number").joinToString(" ")
    } else Modifier
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = rendered,
        onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).then(semanticModifier).drawWithContent {
            drawContent()
            val result = layout ?: return@drawWithContent
            if (result.layoutInput.text != rendered) return@drawWithContent
            val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))
            for (range in underline) {
                val boxes = range.map { result.getBoundingBox(it) }.groupBy { it.bottom }
                for ((bottom, line) in boxes) {
                    val y = (bottom - 1.dp.toPx()).coerceAtLeast(0f)
                    drawLine(red, Offset(line.minOf { it.left }, y), Offset(line.maxOf { it.right }, y),
                        strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
                }
            }
        },
        fontSize = 25.sp,
        lineHeight = 43.sp,
        style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl, textAlign = TextAlign.Right)
    )
}

private fun Color.luminanceSafe(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
