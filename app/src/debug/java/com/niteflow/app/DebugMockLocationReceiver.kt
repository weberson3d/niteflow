package com.niteflow.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.SystemClock
import com.google.android.gms.location.LocationServices

/** Debug-only device test hook. This source set is excluded from release builds. */
class DebugMockLocationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!BuildConfig.DEBUG) return
        val pending = goAsync()
        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        if (intent.action == CLEAR_ACTION) {
            try {
                client.setMockMode(false).addOnCompleteListener { pending.finish() }
            } catch (_: SecurityException) {
                pending.finish()
            }
            return
        }
        if (intent.action != SET_ACTION) {
            pending.finish()
            return
        }
        val latitude = intent.getDoubleExtra("latitude", Double.NaN)
        val longitude = intent.getDoubleExtra("longitude", Double.NaN)
        if (!latitude.isFinite() || !longitude.isFinite() || latitude !in -85.0..85.0 || longitude !in -180.0..180.0) {
            pending.finish()
            return
        }
        val location = Location("fused").apply {
            this.latitude = latitude
            this.longitude = longitude
            accuracy = 1f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        try {
            client.setMockMode(true).addOnCompleteListener { modeTask ->
                if (!modeTask.isSuccessful) {
                    pending.finish()
                } else {
                    try {
                        client.setMockLocation(location).addOnCompleteListener { pending.finish() }
                    } catch (_: SecurityException) {
                        pending.finish()
                    }
                }
            }
        } catch (_: SecurityException) {
            pending.finish()
        }
    }

    private companion object {
        const val SET_ACTION = "com.niteflow.app.DEBUG_SET_MOCK_LOCATION"
        const val CLEAR_ACTION = "com.niteflow.app.DEBUG_CLEAR_MOCK_LOCATION"
    }
}
