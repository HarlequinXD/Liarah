package com.harlequinxd.liarah

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harlequinxd.liarah.ui.BottomNav
import com.harlequinxd.liarah.ui.ChatScreen
import com.harlequinxd.liarah.ui.DreamyBackground
import com.harlequinxd.liarah.ui.HeartScreen
import com.harlequinxd.liarah.ui.LifeScreen
import com.harlequinxd.liarah.life.AppVisibility
import com.harlequinxd.liarah.ui.LiarahTheme
import com.harlequinxd.liarah.ui.MemoryScreen
import com.harlequinxd.liarah.ui.OnboardingScreen
import com.harlequinxd.liarah.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val vm: LiarahViewModel by viewModels()

    override fun onStart() {
        super.onStart()
        AppVisibility.visible = true
        vm.onAppVisible()
    }

    override fun onStop() {
        AppVisibility.visible = false
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            LiarahTheme {
                DreamyBackground {
                    LiarahApp(vm)
                }
            }
        }
    }
}

@Composable
fun LiarahApp(vm: LiarahViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importModel(uri)
    }
    val launchImport = { importer.launch(arrayOf("*/*")) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(state.onboarded) {
        if (state.onboarded && android.os.Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.toast) {
        state.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.consumeToast()
        }
    }

    if (!state.onboarded) {
        OnboardingScreen(
            state = state,
            onDownload = vm::startDownload,
            onImport = launchImport,
            onUseInstalled = vm::selectModel,
            onDone = vm::completeOnboarding,
        )
        return
    }

    BackHandler(enabled = state.tab != 0) { vm.selectTab(0) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.weight(1f)) {
            when (state.tab) {
                0 -> ChatScreen(
                    state = state,
                    pops = vm.pops,
                    onSend = vm::send,
                    onStop = vm::stop,
                    onRegenerate = vm::regenerate,
                    onDelete = vm::deleteMessage,
                    onScene = vm::setScene,
                    onOpenSettings = { vm.selectTab(4) },
                )
                1 -> LifeScreen(state)
                2 -> HeartScreen(state)
                3 -> MemoryScreen(
                    state = state,
                    onAdd = vm::addNote,
                    onEdit = vm::editNote,
                    onDelete = vm::deleteNote,
                    onApply = vm::applyMemoriesNow,
                )
                else -> SettingsScreen(
                    state = state,
                    onDownload = vm::startDownload,
                    onImport = launchImport,
                    onUseInstalled = vm::selectModel,
                    onDeleteModel = vm::deleteModel,
                    onCancelDownload = vm::cancelDownload,
                    onTemperature = vm::setTemperature,
                    onMaxTokens = vm::setMaxTokens,
                    onPerformance = vm::setPerformance,
                    onLlmNotes = vm::setLlmNotes,
                    onRomance = vm::setRomance,
                    onConfirmAdult = vm::confirmAdult,
                    onExtraPersona = vm::setExtraPersona,
                    onUserName = vm::setUserName,
                    onReset = vm::resetEverything,
                    onLifeMessages = vm::setLifeMessages,
                    onLifeLlm = vm::setLifeLlm,
                    onRoleplay = vm::setRoleplay,
                )
            }
        }
        BottomNav(state.tab, vm::selectTab)
    }
}
