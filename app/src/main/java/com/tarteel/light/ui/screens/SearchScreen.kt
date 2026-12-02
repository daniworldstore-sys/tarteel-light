package com.tarteel.light.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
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

@Composable
fun SearchScreen(repo: QuranRepository, vm: MainViewModel, onOpen: (Int, Int) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) {
        if (query.isBlank()) emptyList() else repo.search(query)
    }
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("ابحث في السور والآيات…") },
            modifier = Modifier.fillMaxWidth()
        )
        Text("ابحث باسم سورة (مثلاً: البقرة) أو بكلمة من آية.", modifier = Modifier.padding(vertical = 8.dp))
        LazyColumn {
            items(results, key = { it.surah to it.number }) { ayah ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(ayah.surah, ayah.number) }.padding(vertical = 10.dp)) {
                    Text("سورة ${repo.surah(ayah.surah)?.name} — آية ${ayah.number}", fontSize = 14.sp)
                    Text(ayah.text, fontSize = 20.sp)
                }
            }
        }
    }
}
