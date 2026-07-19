package com.niteflow.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground Service do tipo [ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION] (obrigatório
 * a partir do Android 14 / targetSdk 34+).
 *
 * Mantém o tracking de localização ativo mesmo com o app minimizado — essencial para
 * que amigos vejam onde você está e a presença continue sendo delta.
 *
 * O service é iniciado automaticamente quando a permissão de localização é concedida,
 * e para quando o usuário desativa via notificação ou o app é fechado explicitamente.
 */
class LocationForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var workersStarted = false
    private var presentPlaceId: String? = null
    private var presentPlaceName: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        NotificationCenter.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                scope.launch {
                    runCatching { PresenceSyncClient.leave() }
                    stopSelf()
                }
                return START_NOT_STICKY
            }
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIFICATION_ID, notification)
        }

        if (!workersStarted) {
            workersStarted = true
            // Coleta os updates do FusedLocation e emite para o LocationClient.stateFlow.
            scope.launch {
                LocationClient.locationUpdates(this@LocationForegroundService).collect { loc ->
                    LocationClient.emitLocation(loc)
                    // A transição só é emitida após a confirmação autoritativa do servidor.
                    runCatching { PresenceSyncClient.verify(loc) }.getOrNull()?.let { state ->
                        if (state.present && state.placeId != null && state.placeId != presentPlaceId) {
                            if (presentPlaceId != null) {
                                NotificationCenter.showPresence(this@LocationForegroundService, false, presentPlaceId, presentPlaceName)
                            }
                            presentPlaceId = state.placeId
                            presentPlaceName = state.placeName
                            NotificationCenter.showPresence(this@LocationForegroundService, true, state.placeId, state.placeName)
                        } else if (!state.present && presentPlaceId != null) {
                            NotificationCenter.showPresence(this@LocationForegroundService, false, presentPlaceId, presentPlaceName)
                            presentPlaceId = null
                            presentPlaceName = null
                        }
                    }
                }
            }
            // Caixa Supabase: só confirma a entrega depois que o Android conseguiu exibir.
            scope.launch {
                while (true) {
                    runCatching {
                        NotificationCenter.sync(this@LocationForegroundService)
                    }
                    delay(30_000)
                }
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_auria_notification)
        .setContentTitle("Niteflow")
        .setContentText("Rastreando localização para mostrar o que está perto")
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .addAction(
            android.R.drawable.ic_media_pause,
            "Parar",
            PendingIntent.getService(
                this,
                0,
                Intent(this, LocationForegroundService::class.java).apply {
                    action = ACTION_STOP
                },
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rastreamento de localização",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notificação persistente enquanto o Niteflow rastreia sua posição"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "niteflow_location_tracking"
        const val NOTIFICATION_ID = 4821
        const val ACTION_STOP = "com.niteflow.app.STOP_LOCATION"
    }
}
