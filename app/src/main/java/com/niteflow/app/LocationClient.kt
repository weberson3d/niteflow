package com.niteflow.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Wrapper sobre o [FusedLocationProviderClient] (Google Play Services).
 *
 * Escolha técnica: FusedLocationProviderClient em vez do [android.location.LocationManager]
 * nativo porque agrega GPS + Wi-Fi + celular para melhor precisão por menos bateria —
 * padrão da indústria em 2026.
 *
 * O intervalo de ~30s com [Priority.PRIORITY_BALANCED_POWER_ACCURACY] é um bom tradeoff
 * para um app social noturno: precisão suficiente para saber o que está "perto" sem
 * consumir bateria excessiva.
 *
 * **Arquitetura de source-of-truth única**: O [LocationForegroundService] é o único
 * que registra `requestLocationUpdates` no FusedLocationClient. Ele emite cada novo
 * fix para [locationState]. A UI do Compose observa esse StateFlow. Isso evita
 * callbacks duplicados quando o app está em foreground e o service em background.
 */
object LocationClient {

    private lateinit var fusedClient: FusedLocationProviderClient

    /** Fonte única da localização atual. Alimentado pelo [LocationForegroundService]. */
    private val _locationState = MutableStateFlow<android.location.Location?>(null)
    val locationState: StateFlow<android.location.Location?> = _locationState

    /** Deve ser chamado uma vez na inicialização do app (ex.: em Application/Activity). */
    fun init(context: Context) {
        if (!::fusedClient.isInitialized) {
            fusedClient = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        }
    }

    /** Apenas o service deve chamar este método para emitir um novo fix. */
    fun emitLocation(location: android.location.Location) {
        _locationState.value = location
    }

    /** Se a permissão de localização (fine ou coarse) já foi concedida. */
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Single-shot da localização atual. Retorna null se indisponível.
     * Usa [Priority.PRIORITY_BALANCED_POWER_ACCURACY] — precisa da permissão de localização.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        init(context)
        return suspendCancellableCoroutine { cont ->
            fusedClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                null
            ).addOnCompleteListener { task ->
                if (cont.isActive) cont.resume(task.result)
            }
        }
    }

    /**
     * Fluxo contínuo de atualizações de localização.
     *
     * Intervalo de 30s, mínimo de 15s entre updates. Emite cada nova [Location].
     * Cancelar a coleta do flow remove automaticamente o callback (foreground service
     * é quem mantém a coleta viva em background).
     */
    @SuppressLint("MissingPermission")
    fun locationUpdates(context: Context): Flow<Location> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close(); return@callbackFlow
        }
        init(context)
        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            30_000L
        ).apply {
            setMinUpdateIntervalMillis(15_000L)
            setWaitForAccurateLocation(false)
        }.build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { fusedClient.removeLocationUpdates(callback) }
    }
}
