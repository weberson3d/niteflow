package com.niteflow.app

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Controla o ciclo de vida do [LocationForegroundService].
 *
 * O service é iniciado assim que a permissão de localização é concedida
 * e só para se o usuário pedir explicitamente ou o app for fechado.
 */
object LocationController {

    fun startForegroundTracking(context: Context) {
        val intent = Intent(context, LocationForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            @Suppress("DEPRECATION")
            context.startService(intent)
        }
    }

    fun stopForegroundTracking(context: Context) {
        val intent = Intent(context, LocationForegroundService::class.java).apply {
            action = LocationForegroundService.ACTION_STOP
        }
        context.startService(intent) // sempre chama; onStartCommand cuida do stop
    }

    /** True se o service já está rodando (verificação leve). */
    fun isTracking(): Boolean =
        LocationClient.locationState.value != null
}
