package com.niteflow.app

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import java.util.Locale

/**
 * Cálculos de distância geográfica real.
 *
 * Substitui a distância simulada do [SupabaseClient] (que inventava valores
 * com base no número de reviews) pela distância real entre a posição do
 * usuário e cada lugar, usando a fórmula de Haversine.
 */
object DistanceUtils {

    /** Raio médio da Terra, em metros. */
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * Distância em metros entre dois pontos (lat/lng em graus decimais),
     * usando a fórmula de Haversine. Considera a curvatura da Terra.
     */
    fun haversineMeters(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Formata uma distância em metros como string amigável em PT-BR:
     *  - abaixo de 1000m  -> "350 m"
     *  - 1000m ou mais    -> "1,2 km" (vírgula decimal, uma casa)
     */
    fun formatDistance(meters: Double): String = when {
        meters < 1000.0 -> "${meters.toInt()} m"
        meters < 10_000.0 -> {
            val km = meters / 1000.0
            String.format(Locale.forLanguageTag("pt-BR"), "%.1f", km) + " km"
        }
        else -> "${(meters / 1000).toInt()} km"
    }
}
