package com.example

import android.app.Application
import com.example.data.diagnostics.CrashLog

class LuminaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Crashlytics has installed its crash handler by now (it starts from a content provider);
        // ours wraps it, saves the crash to a file for the next launch, then hands over.
        CrashLog.install(this)
    }
}
