package com.smartcard.ai

import android.app.Application
import com.smartcard.ai.di.AppContainer

class SmartCardApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        kotlin.concurrent.thread(name = "Temporary file cleanup") {
            val cutoff = System.currentTimeMillis() - 86_400_000L
            cacheDir.listFiles()?.filter { it.isFile && it.name.startsWith("scan_") &&
                it.name.endsWith(".jpg") && it.lastModified() < cutoff }?.forEach { it.delete() }
            java.io.File(cacheDir, "exports").listFiles()?.filter { it.isFile &&
                it.lastModified() < cutoff }?.forEach { it.delete() }
        }
    }
}
