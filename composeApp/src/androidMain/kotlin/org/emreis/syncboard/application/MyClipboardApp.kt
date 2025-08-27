package org.emreis.syncboard.application

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.emreis.syncboard.initializePlatform

class MyClipboardApp: Application() {
    var sdkInitialised by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        initializePlatform(this)
        CoroutineScope(Dispatchers.IO).launch {
            MobileAds.initialize(this@MyClipboardApp) {
                sdkInitialised = true
            }
        }
    }
}