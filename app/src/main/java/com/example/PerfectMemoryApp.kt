package com.example

import android.app.Application
import com.example.data.local.PerfectMemoryDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.MemoryRepository
import com.example.data.service.AudioPlayerManager
import com.example.data.service.AudioRecorderManager
import com.example.data.service.GitHubUpdateService
import com.example.data.service.LocalBackupService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val database: PerfectMemoryDatabase = PerfectMemoryDatabase.getInstance(app)
    val preferences: PreferencesManager = PreferencesManager(app)
    val repository: MemoryRepository = MemoryRepository(app, database)
    val backupService: LocalBackupService = LocalBackupService(app, database)
    val gitHubUpdateService: GitHubUpdateService = GitHubUpdateService()
    val audioRecorder: AudioRecorderManager = AudioRecorderManager(app)
    val audioPlayer: AudioPlayerManager = AudioPlayerManager()
}

class PerfectMemoryApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Ensure sample notebooks are seeded immediately even before first DB read finishes
        appScope.launch {
            PerfectMemoryDatabase.seedInitialData(container.database)
        }
    }
}
