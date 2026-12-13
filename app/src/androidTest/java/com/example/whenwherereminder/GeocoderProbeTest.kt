package com.example.whenwherereminder

import android.location.Geocoder
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GeocoderProbeTest {
    @Test
    @Suppress("DEPRECATION")
    fun resolvesPublicAddressesAndPlaces() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveGeocoder") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(Geocoder.isPresent())
        val geocoder = Geocoder(context)
        for (query in listOf(
            "10 Bayfront Avenue Singapore", "Orchard MRT Station Singapore",
            "Starbucks Jewel Changi Airport Singapore", "Tokyo Station Japan",
        )) {
            val results = geocoder.getFromLocationName(query, 5).orEmpty()
            Log.i("GeocoderProbe", "$query: ${results.map { it.getAddressLine(0) }}")
            assertTrue(query, results.any { it.hasLatitude() && it.hasLongitude() })
        }
    }
}
