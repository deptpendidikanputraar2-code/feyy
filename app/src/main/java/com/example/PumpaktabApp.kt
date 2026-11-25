package com.example

import android.app.Application
import com.example.core.AppNotificationManager
import com.example.data.PumpaktabRepository
import com.example.data.SyncAndReminderWorker

class PumpaktabApp : Application() {
    lateinit var repository: PumpaktabRepository
        private set

    override fun onCreate() {
        super.onCreate()
        AppNotificationManager.createChannels(this)
        repository = PumpaktabRepository(this)
        SyncAndReminderWorker.schedulePeriodic(this)
    }
}
