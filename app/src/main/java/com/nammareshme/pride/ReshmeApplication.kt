package com.nammareshme.pride

import android.app.Application
import androidx.work.Configuration

/**
 * ReshmeApplication — Application class entry point.
 *
 * Responsibilities:
 *  - Provides a custom WorkManager configuration (for ClimateReminderWorker)
 *  - Can host any app-wide singletons (e.g. Timber logging) in future
 */
class ReshmeApplication : Application(), Configuration.Provider {

    override fun onCreate() {
        super.onCreate()
        // Initialize any app-wide libraries here
    }

    /**
     * Custom WorkManager config — uses the default worker factory.
     * Required to implement Configuration.Provider.
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}
