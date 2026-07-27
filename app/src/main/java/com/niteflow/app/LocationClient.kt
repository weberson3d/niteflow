package com.niteflow.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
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
 * O intervalo padrão é 30s com distância mínima de 25m, somente enquanto a Activity
 * está visível. Isso evita rastreamento contínuo e notificação persistente.
 */
object LocationClient {

    private lateinit var fusedClient: FusedLocationProviderClient

    /** Deve ser chamado uma vez na inicialização do app (ex.: em Application/Activity). */
    fun init(context: Context) {
        if (!::fusedClient.isInitialized) {
            fusedClient = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        }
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

    /** Informa se a chave global de localização do aparelho está ligada. */
    fun isDeviceLocationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                manager.isLocationEnabled
            } else {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        }.getOrDefault(false)
    }

    /**
     * Single-shot da localização atual. Quando ainda não há um fix novo (situação
     * frequente logo após a instalação), usa a última posição conhecida enquanto
     * o fluxo contínuo obtém a posição real.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        init(context)
        return suspendCancellableCoroutine { cont ->
            fusedClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                null
            ).addOnCompleteListener { task ->
                val current = task.result
                if (current != null) {
                    if (cont.isActive) cont.resume(current)
                    return@addOnCompleteListener
                }
                Log.w("LocationClient", "Sem fix atual; tentando última localização conhecida", task.exception)
                fusedClient.lastLocation.addOnCompleteListener { lastTask ->
                    if (cont.isActive) cont.resume(lastTask.result)
                }
            }
        }
    }

    /**
     * Fluxo contínuo de atualizações de localização.
     *
     * Intervalo de 30s, mínimo de 15s entre updates. Emite cada nova [Location].
     * Cancelar a coleta do flow remove automaticamente o callback.
     */
    @SuppressLint("MissingPermission")
    fun locationUpdates(
        context: Context,
        intervalMillis: Long = 30_000L,
        minDistanceMeters: Float = 25f
    ): Flow<Location> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close(); return@callbackFlow
        }
        init(context)
        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            intervalMillis
        ).apply {
            setMinUpdateIntervalMillis((intervalMillis / 2).coerceAtLeast(15_000L))
            setMinUpdateDistanceMeters(minDistanceMeters)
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
