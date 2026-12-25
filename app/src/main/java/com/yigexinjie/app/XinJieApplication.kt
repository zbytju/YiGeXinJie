package com.yigexinjie.app

import android.app.Application
import com.yigexinjie.app.data.backup.BackupManager
import com.yigexinjie.app.data.db.AppDatabase
import com.yigexinjie.app.data.network.DeepSeekClient
import com.yigexinjie.app.data.network.OnePhotoFetcher
import com.yigexinjie.app.data.prefs.SettingsRepository
import com.yigexinjie.app.data.repository.XinJieRepository
import com.yigexinjie.app.data.sync.AiSyncEngine

class XinJieApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var onePhotoFetcher: OnePhotoFetcher
        private set
    lateinit var deepSeekClient: DeepSeekClient
        private set
    lateinit var syncEngine: AiSyncEngine
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var repository: XinJieRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        onePhotoFetcher = OnePhotoFetcher(this, database.onePhotoDao())
        deepSeekClient = DeepSeekClient()
        syncEngine = AiSyncEngine(this, database, settingsRepository, deepSeekClient)
        backupManager = BackupManager(this, database, settingsRepository)
        repository = XinJieRepository(
            db = database,
            settingsRepo = settingsRepository,
            onePhotoFetcher = onePhotoFetcher,
            syncEngine = syncEngine,
            backupManager = backupManager
        )
    }
}
