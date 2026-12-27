package com.cyberos.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cyberos.app.data.ResearchSyncWorker
import com.cyberos.app.data.DailyDigestWorker
import com.cyberos.app.data.CyberNotificationChannels
import com.cyberos.app.ui.CyberOSApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Schedule periodic research / writeup sync (WorkManager survives reboots).
        ResearchSyncWorker.schedule(applicationContext)
        CyberNotificationChannels.ensure(applicationContext)
        DailyDigestWorker.schedule(applicationContext)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        enableEdgeToEdge()
        setContent {
            CyberOSApp()
        }
    }
}
