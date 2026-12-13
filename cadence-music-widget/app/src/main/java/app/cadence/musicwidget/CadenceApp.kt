package app.cadence.musicwidget

import android.app.Application
import app.cadence.musicwidget.data.SettingsRepository
import app.cadence.musicwidget.media.MediaStateRepository

class CadenceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize lightweight singletons
        SettingsRepository.getInstance(this)
        MediaStateRepository.getInstance(this)
    }
}
