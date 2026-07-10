package com.niteflow.app

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/**
 * Grade Web Mercator com centros separados por 2 km.
 *
 * A chave é estável para a mesma célula e funciona como um geohash de tamanho
 * fixo: qualquer posição dentro da célula consulta o mesmo registro no
 * Supabase, impedindo uma nova chamada ao Google Places.
 */
internal object AreaGrid {
    const val SEARCH_RADIUS_METERS = 2_000
    private const val CELL_SIZE_METERS = 2_000.0
    private const val EARTH_RADIUS_METERS = 6_378_137.0

    data class Cell(
        val key: String,
        val centerLatitude: Double,
        val centerLongitude: Double
    )

    fun cellFor(latitude: Double, longitude: Double): Cell {
        val lat = latitude.coerceIn(-85.0, 85.0)
        val x = EARTH_RADIUS_METERS * Math.toRadians(longitude)
        val y = EARTH_RADIUS_METERS * ln(tan(PI / 4.0 + Math.toRadians(lat) / 2.0))
        val xIndex = floor(x / CELL_SIZE_METERS).toLong()
        val yIndex = floor(y / CELL_SIZE_METERS).toLong()
        val centerX = (xIndex + 0.5) * CELL_SIZE_METERS
        val centerY = (yIndex + 0.5) * CELL_SIZE_METERS
        val centerLongitude = Math.toDegrees(centerX / EARTH_RADIUS_METERS)
        val centerLatitude = Math.toDegrees(2.0 * atan(exp(centerY / EARTH_RADIUS_METERS)) - PI / 2.0)

        return Cell(
            key = "g2_${xIndex}_${yIndex}",
            centerLatitude = centerLatitude,
            centerLongitude = centerLongitude
        )
    }
}
