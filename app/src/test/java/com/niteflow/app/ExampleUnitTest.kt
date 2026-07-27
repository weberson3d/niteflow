package com.niteflow.app

import org.junit.Test

import org.junit.Assert.*

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun liveHour_acceptsCurrentAndPreviousHourAcrossMidnight() {
        assertTrue(OutscraperClient.isLiveHourCurrent(currentHour = 1, reportedHour = 1))
        assertTrue(OutscraperClient.isLiveHourCurrent(currentHour = 1, reportedHour = 0))
        assertTrue(OutscraperClient.isLiveHourCurrent(currentHour = 0, reportedHour = 23))
    }

    @Test
    fun liveHour_rejectsStaleOutscraperReading() {
        assertFalse(OutscraperClient.isLiveHourCurrent(currentHour = 1, reportedHour = 22))
        assertFalse(OutscraperClient.isLiveHourCurrent(currentHour = 1, reportedHour = 23))
    }

    @Test
    fun outscraperQuery_usesPlaceNameAndAddressInsteadOfCachedPlaceIdLookup() {
        val place = Place(
            id = 1,
            name = "Deu Praia - Cozinha e Bar",
            category = "Bar",
            reviews = 438,
            rating = 4.3,
            distance = "6,2 km",
            occupancyPct = 0,
            closesAt = "Aberto agora",
            stories = 0,
            placeId = "ChIJPZCQBWpR3ZIRpDemGzA0EfE",
            searchAddress = "Av. B - Cidade Jardim, Parauapebas - PA, Brasil"
        )

        assertEquals(
            "Deu Praia - Cozinha e Bar, Av. B - Cidade Jardim, Parauapebas - PA, Brasil",
            OutscraperClient.localizedQuery(place)
        )
    }

    @Test
    fun catalogRefresh_preservesValidatedLiveMovementUntilRevalidation() {
        val live = Place(
            id = 1,
            name = "Rancho Gastrobar",
            category = "Bar",
            reviews = 100,
            rating = 4.5,
            distance = "1 km",
            occupancyPct = 35,
            closesAt = "Aberto",
            stories = 0,
            placeId = "rancho",
            liveMovementAvailable = true,
            liveMovementLabel = "Em tempo real: não muito movimentado",
            liveMovementFetchedAt = java.time.Instant.parse("2026-07-27T01:32:06Z")
        )
        val refreshedCatalog = live.copy(
            occupancyPct = 0,
            liveMovementAvailable = false,
            liveMovementLabel = null,
            liveMovementFetchedAt = null
        )

        val merged = mergeCatalogRuntimeState(listOf(refreshedCatalog), listOf(live)).single()

        assertTrue(merged.liveMovementAvailable)
        assertEquals(35, merged.occupancyPct)
        assertEquals("Em tempo real: não muito movimentado", merged.liveMovementLabel)
    }

    @Test
    fun liveCard_usesProviderLabelInsteadOfInventingBandName() {
        val rancho = Place(
            id = 1,
            name = "Rancho Gastrobar",
            category = "Bar",
            reviews = 100,
            rating = 4.5,
            distance = "1 km",
            occupancyPct = 35,
            closesAt = "Aberto",
            stories = 0,
            placeId = "rancho",
            liveMovementAvailable = true,
            liveMovementLabel = "Em tempo real: não muito movimentado"
        )

        assertEquals("Não muito movimentado", liveMovementStatusName(rancho))
    }
}
