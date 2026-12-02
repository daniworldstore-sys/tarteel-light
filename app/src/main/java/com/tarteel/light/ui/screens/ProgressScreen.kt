package com.tarteel.light.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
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
import com.tarteel.light.ui.MainViewModel
import com.tarteel.light.ui.todayString

@Composable
fun ProgressScreen(vm: MainViewModel) {
    val progress by vm.progress.collectAsState()
    val stats by vm.dailyStats.collectAsState()
    val settings by vm.settings.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    val today = stats.firstOrNull { it.date == todayString() }
    val todayDone = (today?.ayahsReviewed ?: 0) + (today?.ayahsRecited ?: 0)
    var goal by remember { mutableStateOf(settings.dailyGoalAyahs.toFloat()) }

    LazyColumn(Modifier.padding(16.dp)) {
        item {
            Text("تقدمي", fontSize = 22.sp)
            Text("🔥 سلسلة الأيام المتتالية: ${vm.streakDays()} يوم")
            Text("سور محفوظة: ${progress.count { it.memorized }} من 114")
            Text("آيات روجعت إجمالاً: ${stats.sumOf { it.ayahsReviewed }}  •  آيات تلوتها: ${stats.sumOf { it.ayahsRecited }}")
            Text("هدف اليوم: $todayDone / ${settings.dailyGoalAyahs} آيات")
            Row {
                Text("تغيير الهدف اليومي")
                Slider(
                    value = goal, onValueChange = { goal = it },
                    onValueChangeFinished = { vm.setDailyGoal(goal.toInt()) },
                    valueRange = 1f..50f, modifier = Modifier.weight(1f)
                )
            }
            Text("إشاراتي المرجعية (${bookmarks.size})", fontSize = 18.sp, modifier = Modifier.padding(top = 12.dp))
        }
        items(bookmarks, key = { it.id }) { b ->
            Text("سورة ${b.surahNumber} — آية ${b.ayahNumber}", modifier = Modifier.padding(vertical = 4.dp))
        }
        item {
            Text("آخر 7 أيام", fontSize = 18.sp, modifier = Modifier.padding(top = 12.dp))
            stats.take(7).forEach { d ->
                Text("${d.date}: ${d.ayahsReviewed + d.ayahsRecited} آيات، ${d.errors} أخطاء")
            }
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), enabled = false) {
                Text("مزامنة سحابية؟ غير متوفرة في هذه النسخة — بياناتك على جهازك فقط")
            }
        }
    }
}
