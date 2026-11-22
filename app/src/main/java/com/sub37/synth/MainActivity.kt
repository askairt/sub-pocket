package com.sub37.synth

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sub37.synth.audio.AndroidMidiController
import com.sub37.synth.audio.NativeSynth
import com.sub37.synth.ui.components.SubPocketSplashOverlay
import com.sub37.synth.ui.screens.SynthScreen

class MainActivity : ComponentActivity() {
    private val midiStatusState = mutableStateOf("No MIDI device")
    private lateinit var midiController: AndroidMidiController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep screen on during performance and use immersive fullscreen
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        midiController = AndroidMidiController(this) { status ->
            midiStatusState.value = status
        }

        setContent {
            var showSplash by remember { mutableStateOf(true) }
            Box(modifier = Modifier.fillMaxSize()) {
                SynthScreen(
                    midiStatus = midiStatusState.value,
                    splashActive = showSplash
                )
                if (showSplash) {
                    SubPocketSplashOverlay(onFinished = { showSplash = false })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        NativeSynth.nativeStart()
        midiController.start()
    }

    override fun onPause() {
        NativeSynth.nativeStopRecording()
        midiController.stop()
        NativeSynth.nativeStop()
        super.onPause()
    }
}
