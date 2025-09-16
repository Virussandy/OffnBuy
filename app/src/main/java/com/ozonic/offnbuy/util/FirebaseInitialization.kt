package com.ozonic.offnbuy.util

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.ozonic.offnbuy.BuildConfig
import com.ozonic.offnbuy.data.local.AppDatabase

class FirebaseInitialization : Application() {

    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    override fun onCreate() {
        super.onCreate()

        val firebaseAppCheck = FirebaseAppCheck.getInstance()
        firebaseAppCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        FirebaseMessaging.getInstance().subscribeToTopic("all")
        createNotificationChannel(this)
        initializeRemoteConfig()
    }

    private fun initializeRemoteConfig() {
        val remoteConfig: FirebaseRemoteConfig = Firebase.remoteConfig
        val configSettings = remoteConfigSettings {
            // Fetch fresh values every hour in production. For debug, fetch immediately.
            minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0 else 3600
        }
        remoteConfig.setConfigSettingsAsync(configSettings)

        // You can set default values in case the fetch fails.
        // This is good practice but not strictly necessary for secrets.
        // remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)

        remoteConfig.fetchAndActivate()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val updated = task.result
                    Log.d("FirebaseConfig", "Config params updated: $updated")
                } else {
                    Log.d("FirebaseConfig", "Fetch failed")
                }
            }
    }
    fun createNotificationChannel(context: Context) {
        val name = "Good Deals"
        val descriptionText = "Get notified about best deals!"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel("good_deals_channel", name, importance).apply {
            description = descriptionText
        }

        val notificationManager: NotificationManager =
            context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}