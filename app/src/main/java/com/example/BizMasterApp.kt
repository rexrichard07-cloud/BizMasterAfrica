package com.example

import android.app.Application
import com.example.data.cloud.CloudBusinessRepository
import com.example.data.cloud.CloudSyncManager
import com.example.data.local.BizMasterDatabase
import com.example.data.preferences.SettingsRepository
import com.example.data.repository.BusinessRepository
import com.example.util.NetworkMonitor

class AppContainer(application: Application) {
    val database: BizMasterDatabase by lazy { BizMasterDatabase.getInstance(application) }
    val repository: BusinessRepository by lazy { BusinessRepository(database) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(application) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(application) }
    val cloudRepository: CloudBusinessRepository by lazy { CloudBusinessRepository(application) }
    val cloudSyncManager: CloudSyncManager by lazy {
        CloudSyncManager(database, cloudRepository, settingsRepository, networkMonitor)
    }
}

class BizMasterApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
