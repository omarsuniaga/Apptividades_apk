package com.example.data

import com.example.data.remote.VenueDto
import com.example.data.remote.toDomainVenues
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regresión: un lugar con latitude/longitude = null en lab_venues hacía fallar
 * toda la carga con JsonDataException ("Expected a double but was NULL").
 */
class VenueDtoParsingTest {

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter<List<VenueDto>>(
        Types.newParameterizedType(List::class.java, VenueDto::class.java),
    )

    @Test
    fun `lugares sin coordenadas no rompen la carga y se omiten`() {
        val json = """
            [
              {"id":"a","owner_id":"o","name":"Club Med Punta Cana","latitude":18.5452,"longitude":-68.3495},
              {"id":"b","owner_id":"o","name":"Hotel Meliá (Bávaro)","latitude":null,"longitude":null,"chain":"Meliá"},
              {"id":"c","owner_id":"o","name":"Solo latitud","latitude":18.6,"longitude":null}
            ]
        """.trimIndent()

        val venues = adapter.fromJson(json).orEmpty().toDomainVenues()

        assertEquals(listOf("Club Med Punta Cana"), venues.map { it.name })
        assertEquals(18.5452, venues.single().latitude, 0.0001)
    }
}
