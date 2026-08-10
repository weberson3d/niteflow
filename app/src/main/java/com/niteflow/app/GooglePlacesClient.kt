package com.niteflow.app

import org.json.JSONObject

/**
 * Compatibilidade de tipos para o catálogo legado.
 *
 * Descoberta e download de fotos são tarefas exclusivas do backend. Manter as
 * operações bloqueadas aqui impede que uma futura chamada acidental gere acesso
 * direto do Android ao Google Places.
 */
internal object GooglePlacesClient {
    suspend fun searchFirstPage(@Suppress("UNUSED_PARAMETER") cell: AreaGrid.Cell): List<JSONObject> =
        error("Descoberta de lugares é executada exclusivamente pelo backend Supabase")

    suspend fun downloadCoverPhoto(@Suppress("UNUSED_PARAMETER") photoName: String): DownloadedPhoto? = null

    data class DownloadedPhoto(val bytes: ByteArray, val contentType: String)
}
