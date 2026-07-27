package com.niteflow.app

import android.location.Location
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Mantém o mapeamento independente da tela exibida pela Activity.
 *
 * A fila é global ao processo e confluente: se o usuário mudar novamente de
 * área enquanto uma pesquisa termina, somente a posição mais recente fica
 * pendente. O banco continua sendo a trava autoritativa contra pesquisas
 * duplicadas entre aparelhos.
 */
internal object AreaMappingCoordinator {
    sealed interface Status {
        data object Idle : Status
        data class Mapping(val areaKey: String, val attempt: Int) : Status
        data class WaitingRetry(
            val areaKey: String,
            val attempt: Int,
            val message: String
        ) : Status
        data class Completed(
            val areaKey: String,
            val placesSaved: Int,
            val googleSearchExecuted: Boolean,
            val completionId: Long = System.nanoTime()
        ) : Status
        data class Failed(val areaKey: String, val message: String) : Status
    }

    private data class Request(val location: Location, val force: Boolean)

    private const val TAG = "AreaMapping"
    private val retryDelaysMs = longArrayOf(15_000L, 45_000L, 120_000L, 300_000L, 600_000L)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requests = Channel<Request>(Channel.CONFLATED)
    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    @Volatile private var activeAreaKey: String? = null
    @Volatile private var lastCompletedAreaKey: String? = null
    @Volatile private var lastLocation: Location? = null
    @Volatile private var retryRequestedAreaKey: String? = null

    init {
        scope.launch {
            for (request in requests) process(request)
        }
    }

    fun enqueue(location: Location, force: Boolean = false) {
        if (!location.latitude.isFinite() || !location.longitude.isFinite()) return
        val copy = Location(location)
        val areaKey = AreaGrid.cellFor(copy.latitude, copy.longitude).key
        lastLocation = copy
        if (force && areaKey == activeAreaKey) {
            retryRequestedAreaKey = areaKey
            Log.i(TAG, "Retentativa imediata solicitada area=$areaKey")
            return
        }
        if (!force && (areaKey == activeAreaKey || areaKey == lastCompletedAreaKey)) return
        Log.i(TAG, "Enfileirando area=$areaKey force=$force")
        requests.trySend(Request(copy, force))
    }

    fun retry() {
        lastLocation?.let { enqueue(it, force = true) }
    }

    fun dismissFeedback() {
        if (_status.value !is Status.Mapping && _status.value !is Status.WaitingRetry) {
            _status.value = Status.Idle
        }
    }

    private suspend fun process(request: Request) {
        val areaKey = AreaGrid.cellFor(request.location.latitude, request.location.longitude).key
        if (!request.force && areaKey == lastCompletedAreaKey) return
        activeAreaKey = areaKey

        for (attemptIndex in 0..retryDelaysMs.size) {
            val attempt = attemptIndex + 1
            _status.value = Status.Mapping(areaKey, attempt)
            Log.i(TAG, "Iniciando area=$areaKey tentativa=$attempt")
            try {
                val result = PlaceAreaMapper.ensureAreaMapped(request.location)
                lastCompletedAreaKey = result.areaKey
                _status.value = Status.Completed(
                    areaKey = result.areaKey,
                    placesSaved = result.placesSaved,
                    googleSearchExecuted = result.googleSearchExecuted
                )
                Log.i(
                    TAG,
                    "Concluida area=${result.areaKey} google=${result.googleSearchExecuted} lugares=${result.placesSaved}"
                )
                activeAreaKey = null
                return
            } catch (cancellation: CancellationException) {
                activeAreaKey = null
                throw cancellation
            } catch (error: Exception) {
                val message = userMessage(error)
                Log.e(TAG, "Falha area=$areaKey tentativa=$attempt: $message", error)
                if (attemptIndex == retryDelaysMs.size) {
                    _status.value = Status.Failed(areaKey, message)
                    activeAreaKey = null
                    return
                }
                _status.value = Status.WaitingRetry(areaKey, attempt, message)
                waitForRetry(areaKey, retryDelaysMs[attemptIndex])
            }
        }
    }

    private suspend fun waitForRetry(areaKey: String, delayMs: Long) {
        var remaining = delayMs
        while (remaining > 0L && retryRequestedAreaKey != areaKey) {
            val step = minOf(remaining, 1_000L)
            delay(step)
            remaining -= step
        }
        if (retryRequestedAreaKey == areaKey) retryRequestedAreaKey = null
    }

    private fun userMessage(error: Exception): String = when {
        error is AreaMappingInProgressException ->
            "Outra tentativa ainda está sendo finalizada. Vamos tentar novamente."
        error is IOException || error.cause is IOException ->
            "Sem conexão com o servidor. A busca continuará automaticamente."
        else -> error.message?.takeIf { it.isNotBlank() }
            ?: "Não foi possível mapear esta área."
    }
}
