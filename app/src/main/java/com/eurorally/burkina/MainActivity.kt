package com.eurorally.burkina

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eurorally.burkina.data.ActiveModal
import com.eurorally.burkina.data.AppScreen
import com.eurorally.burkina.ui.GameViewModel
import com.eurorally.burkina.ui.screens.*
import com.eurorally.burkina.ui.theme.EuroRallyTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive full-bleed landscape experience
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            EuroRallyTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                // Proper Android back navigation for modals & sub-screens
                BackHandler(enabled = state.activeModal != ActiveModal.None || state.screen != AppScreen.GARAGE) {
                    when {
                        state.activeModal != ActiveModal.None -> viewModel.closeModal()
                        state.screen == AppScreen.RACE || state.screen == AppScreen.COUNTDOWN -> viewModel.pauseRace()
                        state.screen == AppScreen.PAUSE -> viewModel.resumeRace()
                        state.screen == AppScreen.FINISH -> viewModel.returnToGarage()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (state.screen) {
                        AppScreen.BOOT -> BootScreen(
                            state = state,
                            onEnterGarage = { viewModel.enterGarageFromBoot() }
                        )
                        AppScreen.GARAGE -> GarageScreen(
                            state = state,
                            viewModel = viewModel
                        )
                        AppScreen.COUNTDOWN,
                        AppScreen.RACE,
                        AppScreen.PAUSE,
                        AppScreen.FINISH -> {
                            RaceScreen(
                                state = state,
                                viewModel = viewModel
                            )
                            if (state.screen == AppScreen.PAUSE && state.activeModal == ActiveModal.None) {
                                PauseOverlay(viewModel = viewModel)
                            }
                            if (state.screen == AppScreen.FINISH) {
                                state.finishResult?.let { FinishOverlay(it, viewModel) }
                            }
                        }
                    }

                    // Active global modals
                    when (val modal = state.activeModal) {
                        ActiveModal.None -> Unit
                        ActiveModal.Settings -> SettingsModal(state, viewModel)
                        ActiveModal.TrackSelect -> TrackSelectModal(state, viewModel)
                        ActiveModal.Career -> CareerModal(state, viewModel)
                        ActiveModal.ShopCash -> ShopCashModal(viewModel)
                        is ActiveModal.ConfirmDialog -> ConfirmDialogModal(modal, viewModel)
                    }

                    // Floating toast notification
                    ToastBanner(
                        toast = state.toast,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 48.dp)
                    )
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseRace()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_DPAD_LEFT -> viewModel.inputLeft = true
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> viewModel.inputRight = true
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_DPAD_UP -> viewModel.inputGas = true
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> viewModel.inputBrake = true
            KeyEvent.KEYCODE_SPACE -> viewModel.inputHand = true
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> viewModel.inputNitro = true
            KeyEvent.KEYCODE_E -> viewModel.inputShift = true
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_DPAD_LEFT -> viewModel.inputLeft = false
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> viewModel.inputRight = false
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_DPAD_UP -> viewModel.inputGas = false
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> viewModel.inputBrake = false
            KeyEvent.KEYCODE_SPACE -> viewModel.inputHand = false
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> viewModel.inputNitro = false
            KeyEvent.KEYCODE_E -> viewModel.inputShift = false
            else -> return super.onKeyUp(keyCode, event)
        }
        return true
    }
}
