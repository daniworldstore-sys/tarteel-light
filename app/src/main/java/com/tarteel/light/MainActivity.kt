package com.tarteel.light

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tarteel.light.ui.MainViewModel
import com.tarteel.light.ui.ReciteViewModel
import com.tarteel.light.ui.screens.ReciteScreen
import com.tarteel.light.ui.screens.SurahListScreen
import com.tarteel.light.ui.theme.TarteelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TarteelApp
        setContent {
            val mainVm: MainViewModel = viewModel(factory = MainViewModel.Factory(app))
            val settings by mainVm.settings.collectAsState()
            TarteelTheme(darkMode = settings.darkMode) { App(app, mainVm) }
        }
    }
}

@Composable
fun App(app: TarteelApp, mainVm: MainViewModel) {
    val nav = rememberNavController()
    Scaffold { padding ->
        NavHost(nav, startDestination = "list", modifier = Modifier.padding(padding)) {
            composable("list") {
                SurahListScreen(
                    repo = app.repo, vm = mainVm,
                    onOpenSurah = { s, a -> nav.navigate("recite/$s/$a") }
                )
            }
            composable(
                "recite/{surah}/{ayah}",
                arguments = listOf(navArgument("surah") { type = NavType.IntType }, navArgument("ayah") { type = NavType.IntType })
            ) { entry ->
                val args = entry.arguments ?: return@composable
                val surah = app.repo.surah(args.getInt("surah")) ?: return@composable
                val ayah = args.getInt("ayah").coerceIn(1, surah.ayahCount)
                val vm: ReciteViewModel = viewModel(factory = ReciteViewModel.Factory(app, app.repo, surah.number, ayah))
                ReciteScreen(surah.name, surah.number, ayah, vm, { nav.popBackStack() }) { mainVm.saveLastPosition(surah.number, it) }
            }
        }
    }
}
