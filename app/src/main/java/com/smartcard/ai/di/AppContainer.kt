package com.smartcard.ai.di

import android.content.Context
import com.smartcard.ai.data.db.AppDatabase
import com.smartcard.ai.data.repository.CardRepository
import com.smartcard.ai.export.ExportManager
import com.smartcard.ai.notification.FollowUpNotificationManager
import com.smartcard.ai.ocr.OcrEngine
import com.smartcard.ai.security.SecurityManager

class AppContainer(private val context: Context) {
    val database: AppDatabase by lazy {
        AppDatabase.getDatabase(context)
    }

    val repository: CardRepository by lazy {
        CardRepository(database.cardDao(), context)
    }

    val ocrEngine: OcrEngine by lazy {
        OcrEngine(context)
    }

    val securityManager: SecurityManager by lazy {
        SecurityManager(context)
    }

    val exportManager: ExportManager by lazy {
        ExportManager(context)
    }

    val followUpNotificationManager: FollowUpNotificationManager by lazy {
        FollowUpNotificationManager(context)
    }
}
