package com.example

import android.app.Application
import com.example.data.local.PerfectMemoryDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.MemoryRepository
import com.example.data.service.AudioPlayerManager
import com.example.data.service.AudioRecorderManager
import com.example.data.service.CloudBackupConnectorService
import com.example.data.service.GitHubUpdateService
import com.example.data.service.LocalBackupService
import org.osmdroid.config.Configuration
import java.io.File

class AppContainer(app: Application) {
    val database: PerfectMemoryDatabase = PerfectMemoryDatabase.getInstance(app)
    val preferences: PreferencesManager = PreferencesManager(app)
    val repository: MemoryRepository = MemoryRepository(app, database)
    val backupService: LocalBackupService = LocalBackupService(app, database)
    val cloudBackupConnector: CloudBackupConnectorService = CloudBackupConnectorService(backupService)
    val gitHubUpdateService: GitHubUpdateService = GitHubUpdateService()
    val audioRecorder: AudioRecorderManager = AudioRecorderManager(app)
    val audioPlayer: AudioPlayerManager = AudioPlayerManager()
}

class PerfectMemoryApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Configure osmdroid tile cache strictly inside app cache (zero storage permissions)
        val osmBase = File(cacheDir, "osmdroid").apply { mkdirs() }
        val osmTiles = File(osmBase, "tiles").apply { mkdirs() }
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = osmBase
            osmdroidTileCache = osmTiles
        }
        container = AppContainer(this)
    }
}
