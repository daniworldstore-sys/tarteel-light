package com.tarteel.light.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tarteel.light.data.QuranRepository
import com.tarteel.light.ui.MainViewModel

@Composable
fun SurahListScreen(
    repo: QuranRepository, vm: MainViewModel, onOpenSurah: (Int, Int) -> Unit,
    voiceActive: Boolean, voiceMessage: String?, onVoice: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val settings by vm.settings.collectAsState()
    val all = repo.allSurahs()
    val list = if (query.isBlank()) all else all.filter {
        it.name.contains(query) || it.englishName.contains(query, ignoreCase = true) ||
            it.number.toString() == query.trim()
    }
    LazyColumn {
        item {
            Card(Modifier.fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("السلام عليكم 👋", fontSize = 18.sp)
                    if (settings.lastSurah != 1 || settings.lastAyah != 1) {
                        Text(
                            "متابعة من: سورة ${repo.surah(settings.lastSurah)?.name} — آية ${settings.lastAyah}",
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .clickable { onOpenSurah(settings.lastSurah, settings.lastAyah) }
                        )
                    }
                }
            }
            Button(onClick = onVoice, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Text(if (voiceActive) "إيقاف البحث بالصوت" else "اقرأ من أي مكان")
            }
            voiceMessage?.let { Text(it, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("ابحث باسم السورة أو رقمها…") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
        }
        items(list, key = { it.number }) { s ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpenSurah(s.number, 1) }.padding(16.dp)
            ) {
                Text("${s.number}. ", fontSize = 18.sp)
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontSize = 20.sp)
                    Text("${s.typeArabic} • ${s.ayahCount} آيات • صفحة ${s.startPage}")
                }
            }
        }
    }
}
