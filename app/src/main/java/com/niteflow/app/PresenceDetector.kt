package com.niteflow.app

import android.location.Location

/**
 * Detecta automaticamente em qual lugar o usuário está, com base na proximidade
 * geográfica real. Substitui a seleção manual/simulada de presença.
 *
 * Escolha técnica: cálculo de proximidade (Haversine a cada update) em vez de
 * [com.google.android.gms.location.GeofencingClient], porque:
 *  - sem limite de 100 geofences (temos 57 lugares e crescendo);
 *  - o LocationForegroundService já mantém updates contínuos, então não há
 *    ganho em registrar geofences separadamente;
 *  - muito mais fácil de debugar e ajustar o raio.
 *
 * O raio de [PRESENCE_RADIUS_METERS] (75m) reflete a precisão típica do GPS
 * urbano em baladas/bares: perto o bastante pra "estar no local", longe o
 * bastante pra englobar o estabelecimento inteiro.
 */
object PresenceDetector {

    /** Distância máxima para considerar que o usuário "está" no local. */
    private const val PRESENCE_RADIUS_METERS = 75.0

    /**
     * Retorna o id do lugar mais próximo dentro do raio de presença, ou null
     * se o usuário não estiver perto o suficiente de nenhum lugar.
     *
     * Considera a [accuracy] da leitura do GPS: se a precisão for maior que o
     * raio de presença, relaxamos o threshold (accuracy + radius) pra evitar
     * flutuar entre "presente" e "ausente" quando o GPS está impreciso.
     */
    internal fun detectPresentPlace(userLocation: Location, places: List<Place>): Int? {
        if (places.isEmpty()) return null
        // Limiar relaxado pela precisão do fix atual do GPS.
        val effectiveRadius = PRESENCE_RADIUS_METERS +
            if (userLocation.hasAccuracy()) userLocation.accuracy.toDouble() else 0.0

        var nearestId: Int? = null
        var nearestDist = Double.MAX_VALUE
        for (place in places) {
            if (place.latitude == 0.0 && place.longitude == 0.0) continue
            val meters = DistanceUtils.haversineMeters(
                userLocation.latitude, userLocation.longitude,
                place.latitude, place.longitude
            )
            if (meters < effectiveRadius && meters < nearestDist) {
                nearestDist = meters
                nearestId = place.id
            }
        }
        return nearestId
    }
}
