package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.desktop.DesktopShell
import com.example.ui.theme.LinCoreTheme
import com.example.ui.viewmodel.LinCoreViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: LinCoreViewModel by viewModels()
    private var hideStatusBarEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        applyStatusBarVisibility(hide = true)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            LaunchedEffect(prefs.darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (prefs.darkTheme) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (prefs.darkTheme) SystemBarStyle.dark(Color.TRANSPARENT)
                    else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
            }

            LaunchedEffect(prefs.hideStatusBar) {
                hideStatusBarEnabled = prefs.hideStatusBar
                applyStatusBarVisibility(prefs.hideStatusBar)
            }

            LinCoreTheme(darkTheme = prefs.darkTheme) {
                DesktopShell(
                    viewModel = viewModel,
                    onPowerOffRemoveTask = {
                        finishAndRemoveTask()
                    },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyStatusBarVisibility(hideStatusBarEnabled)
        }
    }

    private fun applyStatusBarVisibility(hide: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.attachActivity(this)
    }

    override fun onStop() {
        super.onStop()
        viewModel.detachActivity(this)
        // Automatic hibernate safety snapshot when backgrounded or swiped away
        viewModel.saveSessionSnapshotBlocking()
    }
}
