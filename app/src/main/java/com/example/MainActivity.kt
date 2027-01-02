package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.service.FieldWalkTrackingService
import com.example.ui.navigation.PerfectMemoryAppRoot
import com.example.ui.theme.PerfectMemoryTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private var openStepTrackerTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(FieldWalkTrackingService.EXTRA_OPEN_STEP_TRACKER, false) == true) {
            openStepTrackerTrigger++
        }
        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            PerfectMemoryTheme(themeId = settings.themeId) {
                PerfectMemoryAppRoot(
                    viewModel = viewModel,
                    openStepTrackerTrigger = openStepTrackerTrigger
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(FieldWalkTrackingService.EXTRA_OPEN_STEP_TRACKER, false)) {
            openStepTrackerTrigger++
        }
    }
}
