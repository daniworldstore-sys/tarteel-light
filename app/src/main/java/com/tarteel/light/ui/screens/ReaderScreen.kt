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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

/**
 * Mushaf reading: Uthmani text, adjustable font, night mode (via settings),
 * tap an ayah to save it as "last position" and open recitation for it.
 */
@Composable
fun ReaderScreen(
    surahNumber: Int, repo: QuranRepository, vm: MainViewModel,
    onOpenRecite: (Int, Int) -> Unit, onOpenMemorize: (Int) -> Unit, onBack: () -> Unit
) {
    val surah = repo.surah(surahNumber) ?: return
    val ayahs = remember(surahNumber) { repo.ayahs(surahNumber) }
    val settings by vm.settings.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    var fontSize by remember { mutableStateOf(settings.fontSizeSp) }

    LaunchedEffect(surahNumber) { vm.saveLastPosition(surahNumber, 1) }

    Column {
        Row(Modifier.padding(12.dp)) {
            OutlinedButton(onClick = onBack) { Text("‹ رجوع") }
            Button(onClick = { onOpenMemorize(surahNumber) }, modifier = Modifier.padding(start = 8.dp)) {
                Text("وضع الحفظ")
            }
        }
        Text(
            "سورة ${surah.name}  •  ${surah.typeArabic}  •  ${surah.ayahCount} آيات",
            modifier = Modifier.padding(horizontal = 16.dp), fontSize = 20.sp
        )
        Row(Modifier.padding(horizontal = 16.dp)) {
            Text("حجم الخط")
            Slider(
                value = fontSize, onValueChange = { fontSize = it },
                onValueChangeFinished = { vm.setFontSize(fontSize) },
                valueRange = 16f..36f, modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { vm.setDarkMode(if (settings.darkMode == 2) 1 else 2) }) {
                Text(if (settings.darkMode == 2) "☀️ نهاري" else "🌙 ليلي")
            }
        }
        LazyColumn {
            items(ayahs, key = { it.number }) { ayah ->
                val marked = bookmarks.any { it.surahNumber == surahNumber && it.ayahNumber == ayah.number }
                Column(
                    Modifier.fillMaxWidth().clickable {
                        vm.saveLastPosition(surahNumber, ayah.number)
                        onOpenRecite(surahNumber, ayah.number)
                    }.padding(16.dp)
                ) {
                    Text(ayah.text, fontSize = fontSize.sp, lineHeight = (fontSize + 10).sp)
                    Row {
                        Text("﴿${ayah.number}﴾  ")
                        Text(if (marked) "★ محفوظة في الإشارات" else "☆ إضافة إشارة", modifier = Modifier.clickable {
                            vm.toggleBookmark(surahNumber, ayah.number, marked)
                        })
                        Text("   • اضغط للتلاوة والتصحيح", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}
