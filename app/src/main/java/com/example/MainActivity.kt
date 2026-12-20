package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.diagnostics.CrashReporter
import com.example.ui.desktop.DesktopShell
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LinCoreTheme
import com.example.ui.viewmodel.LinCoreViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: LinCoreViewModel by viewModels()
    private var hideStatusBarEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashReporter.install(applicationContext)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        applyStatusBarVisibility(hide = true)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            var crashLogText by remember { mutableStateOf(CrashReporter.readCrashLog(this@MainActivity)) }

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
                val pendingCrashLog = crashLogText
                if (pendingCrashLog != null) {
                    AlertDialog(
                        onDismissRequest = {
                            CrashReporter.clearCrashLog(this@MainActivity)
                            crashLogText = null
                        },
                        title = { Text("Previous Crash Log") },
                        text = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = pendingCrashLog,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("LinCore Crash Log", pendingCrashLog))
                                    Toast.makeText(this@MainActivity, "Copied crash log", Toast.LENGTH_SHORT).show()
                                },
                            ) {
                                Text("Copy")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    CrashReporter.clearCrashLog(this@MainActivity)
                                    crashLogText = null
                                },
                            ) {
                                Text("Dismiss")
                            }
                        },
                    )
                }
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
