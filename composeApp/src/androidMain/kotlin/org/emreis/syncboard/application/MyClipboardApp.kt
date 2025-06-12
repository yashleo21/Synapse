package org.emreis.syncboard.application

import android.app.Application
import org.emreis.syncboard.initializePlatform

class MyClipboardApp: Application() {

    override fun onCreate() {
        super.onCreate()
        initializePlatform(this)
    }
}