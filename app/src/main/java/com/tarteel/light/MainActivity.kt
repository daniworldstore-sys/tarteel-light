package com.tarteel.light

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tarteel.light.ui.MainViewModel
import com.tarteel.light.ui.ReciteViewModel
import com.tarteel.light.ui.screens.MemorizeScreen
import com.tarteel.light.ui.screens.ProgressScreen
import com.tarteel.light.ui.screens.ReaderScreen
import com.tarteel.light.ui.screens.ReciteScreen
import com.tarteel.light.ui.screens.SearchScreen
import com.tarteel.light.ui.screens.SurahListScreen
import com.tarteel.light.ui.theme.TarteelTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TarteelApp
        setContent {
            val mainVm: MainViewModel = viewModel(factory = MainViewModel.Factory(app))
            val settings by mainVm.settings.collectAsState()
            TarteelTheme(darkMode = settings.darkMode) {
                App(app, mainVm)
            }
        }
    }
}

@Composable
fun App(app: TarteelApp, mainVm: MainViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "list"
    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    "list" to "السور",
                    "search" to "بحث",
                    "progress" to "تقدمي"
                ).forEach { (r, label) ->
                    NavigationBarItem(
                        selected = route == r,
                        onClick = { nav.navigate(r) { popUpTo("list"); launchSingleTop = true } },
                        icon = { Text(if (r == "list") "📖" else if (r == "search") "🔍" else "📈") },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = "list", Modifier.padding(padding)) {
            composable("list") {
                SurahListScreen(
                    repo = app.repo, vm = mainVm,
                    onOpenSurah = { nav.navigate("reader/$it") }
                )
            }
            composable("search") { SearchScreen(repo = app.repo, vm = mainVm) { s, a -> nav.navigate("reader/$s") } }
            composable("progress") { ProgressScreen(vm = mainVm) }
            composable(
                "reader/{surah}",
                arguments = listOf(navArgument("surah") { type = NavType.IntType })
            ) { e ->
                val surah = e.arguments?.getInt("surah") ?: 1
                ReaderScreen(
                    surahNumber = surah, repo = app.repo, vm = mainVm,
                    onOpenRecite = { s, a -> nav.navigate("recite/$s/$a") },
                    onOpenMemorize = { nav.navigate("memorize/$surah") },
                    onBack = { nav.popBackStack() }
                )
            }
            composable(
                "memorize/{surah}",
                arguments = listOf(navArgument("surah") { type = NavType.IntType })
            ) { e ->
                MemorizeScreen(
                    surahNumber = e.arguments?.getInt("surah") ?: 1,
                    repo = app.repo, vm = mainVm, onBack = { nav.popBackStack() }
                )
            }
            composable(
                "recite/{surah}/{ayah}",
                arguments = listOf(
                    navArgument("surah") { type = NavType.IntType },
                    navArgument("ayah") { type = NavType.IntType }
                )
            ) { e ->
                val surah = e.arguments?.getInt("surah") ?: 1
                val ayah = e.arguments?.getInt("ayah") ?: 1
                val reciteVm: ReciteViewModel = viewModel(
                    factory = ReciteViewModel.Factory(app, app.repo)
                )
                ReciteScreen(
                    surahNumber = surah, ayahNumber = ayah,
                    repo = app.repo, mainVm = mainVm, vm = reciteVm,
                    onBack = { reciteVm.stopAll(); nav.popBackStack() }
                )
            }
        }
    }
}
