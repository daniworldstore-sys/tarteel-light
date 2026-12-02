package com.tarteel.light.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.ui.MainViewModel

/**
 * Memorisation mode: ayahs are hidden one by one — tap to reveal,
 * repeat an ayah, then "test yourself" (hide all). Marking a surah
 * memorised updates Room progress and today's daily goal.
 */
@Composable
fun MemorizeScreen(surahNumber: Int, repo: QuranRepository, vm: MainViewModel, onBack: () -> Unit) {
    val surah = repo.surah(surahNumber) ?: return
    val ayahs = remember(surahNumber) { repo.ayahs(surahNumber) }
    var revealed by remember { mutableStateOf(setOf<Int>()) }
    var testMode by remember { mutableStateOf(false) }
    var repeats by remember { mutableStateOf(mapOf<Int, Int>()) }

    Column {
        Row(Modifier.padding(12.dp)) {
            OutlinedButton(onClick = onBack) { Text("‹ رجوع") }
            Button(
                onClick = { testMode = !testMode; revealed = emptySet() },
                modifier = Modifier.padding(start = 8.dp)
            ) { Text(if (testMode) "إنهاء الاختبار" else "اختبر نفسك") }
        }
        Text("حفظ سورة ${surah.name}", Modifier.padding(horizontal = 16.dp), fontSize = 20.sp)
        LazyColumn {
            items(ayahs, key = { it.number }) { ayah ->
                val visible = ayah.number in revealed || (!testMode && ayah.number == 1)
                Column(Modifier.fillMaxWidth().clickable {
                    revealed = if (ayah.number in revealed) revealed - ayah.number else revealed + ayah.number
                }.padding(16.dp)) {
                    Text(if (visible) ayah.text else "•••••  اضغط لإظهار الآية ${ayah.number}  •••••", fontSize = 22.sp)
                    Row {
                        OutlinedButton(onClick = {
                            repeats = repeats + (ayah.number to ((repeats[ayah.number] ?: 0) + 1))
                            revealed = revealed + ayah.number
                        }) { Text("تكرار (${repeats[ayah.number] ?: 0})") }
                        Text("  ﴿${ayah.number}﴾")
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        vm.markSurahMemorized(surahNumber, true)
                        vm.recordDay(ayahsReviewed = ayahs.size)
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) { Text("أتممت حفظ السورة ✓") }
            }
        }
    }
}
