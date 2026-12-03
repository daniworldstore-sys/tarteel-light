package com.tarteel.light

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import com.tarteel.light.ui.VoiceSearchViewModel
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
                val voice: VoiceSearchViewModel = viewModel(factory = VoiceSearchViewModel.Factory(app, app.repo))
                val active by voice.active.collectAsState()
                val message by voice.message.collectAsState()
                val found by voice.match.collectAsState()
                val lifecycle = LocalLifecycleOwner.current.lifecycle
                val context = LocalContext.current
                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (!granted) voice.permissionDenied()
                    else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) voice.start()
                }
                DisposableEffect(voice, lifecycle) {
                    val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) voice.cancel() }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer); voice.cancel() }
                }
                LaunchedEffect(found) {
                    found?.let { hit ->
                        voice.takeMatch()
                        voice.cancel()
                        nav.navigate("recite/${hit.surah}/${hit.ayah}?word=${hit.spokenWordsInAyah}&resume=true")
                    }
                }
                SurahListScreen(
                    repo = app.repo, vm = mainVm,
                    onOpenSurah = { s, a -> voice.cancel(); nav.navigate("recite/$s/$a") },
                    voiceActive = active, voiceMessage = message,
                    onVoice = {
                        if (active) voice.cancel()
                        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice.start()
                        else permission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
            }
            composable(
                "recite/{surah}/{ayah}?word={word}&resume={resume}",
                arguments = listOf(
                    navArgument("surah") { type = NavType.IntType },
                    navArgument("ayah") { type = NavType.IntType },
                    navArgument("word") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("resume") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val args = entry.arguments ?: return@composable
                val surah = app.repo.surah(args.getInt("surah")) ?: return@composable
                val ayah = args.getInt("ayah").coerceIn(1, surah.ayahCount)
                val vm: ReciteViewModel = viewModel(factory = ReciteViewModel.Factory(app, app.repo, surah.number, ayah, args.getInt("word")))
                ReciteScreen(surah.name, surah.number, ayah, vm, args.getBoolean("resume"), { nav.popBackStack() }) { mainVm.saveLastPosition(surah.number, it) }
            }
        }
    }
}
