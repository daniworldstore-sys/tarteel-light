package com.tarteel.light.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.ToneGenerator
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.data.model.AudioState
import com.tarteel.light.data.model.RECITERS
import com.tarteel.light.data.model.WordStatus
import com.tarteel.light.ui.MainViewModel
import com.tarteel.light.ui.ReciteViewModel

/**
 * Recitation + correction (the headline feature).
 *
 * 1) LISTEN: the app listens via Android SpeechRecognizer (Arabic, ar-SA),
 *    compares what you said with the ayah text live, and colours each word:
 *    correct = green, wrong = red, missing = orange, extra = grey.
 *    A short beep + red banner alert you on any mistake.
 * 2) "اسمع التلاوة الصحيحة": streams the correct recitation of the ayah
 *    (or the whole surah) on demand only — no audio is bundled in the APK.
 *    Reciter picker + playback speed (0.5×–2×) + stop / replay.
 * 3) SUMMARY after correction: error count, accuracy, ayahs needing a
 *    retry, a button to replay the correct recitation, then retry.
 * 4) MUTUAL EXCLUSION: listening and playback never run together.
 *    Starting one stops the other (enforced in ReciteViewModel), and the
 *    status banner always shows exactly one state:
 *    🎙️ يستمع… / ▶️ يشغّل التلاوة… / 🔍 يصحح… / جاهز.
 */
@Composable
fun ReciteScreen(
    surahNumber: Int, ayahNumber: Int,
    repo: QuranRepository, mainVm: MainViewModel, vm: ReciteViewModel,
    onBack: () -> Unit
) {
    val surah = repo.surah(surahNumber) ?: return
    val ayahs = remember(surahNumber) { repo.ayahs(surahNumber) }
    var currentAyah by remember { mutableStateOf(ayahNumber.coerceIn(1, ayahs.size)) }
    val ayah = ayahs.firstOrNull { it.number == currentAyah } ?: ayahs.first()
    val state by vm.state.collectAsState()
    val heard by vm.heard.collectAsState()
    val result by vm.result.collectAsState()
    val error by vm.error.collectAsState()
    val reciter by vm.reciter.collectAsState()
    val speed by vm.speed.collectAsState()
    val needsRetry by vm.needsRetry.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    // Start from the real permission state (not always false), so a user who
    // already granted the mic starts listening on the first tap.
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        // Before this fix the first tap only asked for permission and did
        // nothing else — the user had to tap again to start listening.
        if (granted) vm.startListening()
    }

    DisposableEffect(Unit) { onDispose { vm.stopAll() } }
    LaunchedEffect(currentAyah) { vm.setCurrentAyah(surahNumber, currentAyah) }
    // Simple audible alert on a mistake (visual banner is shown too).
    LaunchedEffect(result) {
        if (result != null && result!!.needsRetry) {
            try {
                val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
                tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 200)
                tone.release()
            } catch (_: Exception) {}
        }
    }

    val statusText = when (state) {
        AudioState.LISTENING -> "🎙️ يستمع الآن… اقرأ الآية بصوت واضح"
        AudioState.PLAYING -> "▶️ يشغّل التلاوة الصحيحة… (الاستماع متوقف)"
        AudioState.CHECKING -> "🔍 يصحح تلاوتك…"
        AudioState.IDLE -> "جاهز — اختر: استمع إليّ، أو اسمع التلاوة الصحيحة"
    }

    LazyColumn(Modifier.padding(16.dp)) {
        item {
            Row { OutlinedButton(onClick = onBack) { Text("‹ رجوع") } }
            Text("سورة ${surah.name} — آية $currentAyah", fontSize = 20.sp)
            Text(ayah.text, fontSize = 24.sp, lineHeight = 36.sp, modifier = Modifier.padding(vertical = 12.dp))

            // ---- Status indicator (exactly one state at a time) ----
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(statusText, Modifier.padding(12.dp), fontSize = 16.sp)
            }
            error?.let { Text("⚠️ $it", color = Color.Red, modifier = Modifier.padding(bottom = 8.dp)) }
            if (!vm.listenerAvailable) {
                Text("الاستماع غير متاح على هذا الجهاز (لا يوجد محرك تعرف على الكلام). يمكنك استخدام زر التلاوة الصحيحة.", color = Color.Red)
            }

            // ---- 1) Listen to the user ----
            Button(
                onClick = {
                    if (!hasPermission) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else vm.startListening()
                },
                enabled = state != AudioState.PLAYING,
                modifier = Modifier.fillMaxWidth()
            ) { Text("🎙️ استمع إلى تلاوتي وصحّح لي") }
            if (heard.isNotEmpty()) Text("سمعتك تقول: $heard", modifier = Modifier.padding(vertical = 8.dp))

            // ---- 2) Play the correct recitation ----
            Text("اسمع التلاوة الصحيحة", fontSize = 18.sp, modifier = Modifier.padding(top = 16.dp))
            Row {
                OutlinedButton(onClick = { menuOpen = true }) { Text("القارئ: ${reciter.name} ▾") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    RECITERS.forEach { r ->
                        DropdownMenuItem(text = { Text(r.name) }, onClick = {
                            vm.setReciter(r); menuOpen = false
                        })
                    }
                }
            }
            Row {
                Text("السرعة ${speed}×")
                Slider(
                    value = speed, onValueChange = { vm.setSpeed(it) },
                    valueRange = 0.5f..2f, modifier = Modifier.weight(1f)
                )
            }
            Row {
                Button(
                    onClick = { vm.playCorrect(surahNumber, currentAyah) },
                    enabled = state != AudioState.LISTENING,
                    modifier = Modifier.padding(end = 8.dp)
                ) { Text("▶️ اسمع هذه الآية") }
                OutlinedButton(
                    onClick = { vm.playCorrect(surahNumber, currentAyah, toAyah = ayahs.size) },
                    enabled = state != AudioState.LISTENING
                ) { Text("▶️ اسمع السورة كاملة") }
                OutlinedButton(
                    onClick = { vm.stopAll() },
                    modifier = Modifier.padding(start = 8.dp)
                ) { Text("⏹ إيقاف") }
            }
            Text(
                "ملاحظة: التصحيح الآلي تقريبي — يعتمد على التعرف على الكلام في أندرويد وليس حكماً تجويدياً نهائياً، والتشغيل يحتاج إنترنت (streaming فقط، بلا ملفات صوتية داخل التطبيق).",
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // ---- Word-by-word correction ----
            result?.let { r ->
                Text("نتيجة التصحيح — الدقة ${r.accuracy}٪", fontSize = 18.sp)
                val annotated = buildAnnotatedString {
                    r.words.forEach { w ->
                        val color = when (w.status) {
                            WordStatus.CORRECT -> Color(0xFF0F6B4F)
                            WordStatus.WRONG -> Color.Red
                            WordStatus.MISSING -> Color(0xFFB26A00)
                            WordStatus.EXTRA -> Color.Gray
                        }
                        withStyle(SpanStyle(color = color)) { append(w.word + " ") }
                    }
                }
                Text(annotated, fontSize = 22.sp, modifier = Modifier.padding(vertical = 8.dp))
                Text("✓ صحيح: ${r.correctCount}   ✗ خاطئ: ${r.wrongCount}   − ناقص: ${r.missingCount}")
                if (r.needsRetry) {
                    Text("⚠️ توجد أخطاء في هذه الآية — أعد سماع التلاوة الصحيحة ثم حاول مجدداً.", color = Color.Red)
                }

                // ---- 3) Summary + replay + retry ----
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("ملخص التصحيح", fontSize = 18.sp)
                        Text("عدد الأخطاء: ${r.wrongCount + r.missingCount}  •  الدقة: ${r.accuracy}٪")
                        Text("آيات تحتاج إعادة: ${if (needsRetry.isEmpty()) "لا شيء — أحسنت! 🎉" else needsRetry.joinToString(", ") { "آية $it" }}")
                        Row {
                            Button(onClick = { vm.playCorrect(surahNumber, currentAyah) }) {
                                Text("🔊 أعد سماع الآية الصحيحة")
                            }
                            OutlinedButton(
                                onClick = {
                                    mainVm.recordDay(ayahsReviewed = 0, ayahsRecited = 1, errors = r.wrongCount + r.missingCount)
                                    vm.retryAyah()
                                },
                                modifier = Modifier.padding(start = 8.dp)
                            ) { Text("↻ إعادة المحاولة") }
                        }
                    }
                }
            }
            Row(Modifier.padding(top = 8.dp)) {
                OutlinedButton(
                    onClick = { if (currentAyah > 1) currentAyah-- },
                    enabled = currentAyah > 1
                ) { Text("‹ الآية السابقة") }
                OutlinedButton(
                    onClick = { if (currentAyah < ayahs.size) currentAyah++ },
                    enabled = currentAyah < ayahs.size,
                    modifier = Modifier.padding(start = 8.dp)
                ) { Text("الآية التالية ›") }
            }
        }
    }
}
