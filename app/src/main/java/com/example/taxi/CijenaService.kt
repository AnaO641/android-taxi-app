package com.example.taxi

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Računa cijenu aerodromske vožnje: adresa odredišta se pretvara u koordinate,
 * od OSRM-a se traži udaljenost od aerodroma, a cijena se računa iz udaljenosti
 * i broja kofera.
 */
class CijenaService(private val context: Context) {

    companion object {
        // Koordinate aerodroma, polazna tačka svih aerodromskih vožnji
        private const val AERODROM_LAT = 43.8247
        private const val AERODROM_LNG = 18.3315

        // Najviše 5 istovremenih proračuna cijene (štiti OSRM server od preopterećenja)
        private val semafor = Semaphore(5)
    }

    // Cijena = 3 KM startna + 2 KM po kilometru + 3 KM po koferu.
    // Ako se adresa ne može pronaći ili OSRM ne odgovori, koristi se procjena po dužini adrese.
    suspend fun izracunaj(destinacija: String, brojKofera: Int): Double =
        semafor.withPermit {
            val koordinate = geokodirajAdresu(destinacija)

            val osnovna = if (koordinate != null) {
                val (lat, lng) = koordinate
                val udaljenost = pozovOsrmUdaljenost(AERODROM_LAT, AERODROM_LNG, lat, lng)
                if (udaljenost != null) {
                    3.0 + (udaljenost * 2.0)
                } else {
                    15.0 + (destinacija.length * 0.5)
                }
            } else {
                15.0 + (destinacija.length * 0.5)
            }

            osnovna + (brojKofera * 3.0)
        }

    // Pretvara adresu u koordinate, vraća null ako adresa nije pronađena.
    // Radi na I/O niti jer Geocoder ide na mrežu.
    private suspend fun geokodirajAdresu(adresa: String): Pair<Double, Double>? =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val rezultati = geocoder.getFromLocationName(adresa, 1)
                val prvi = rezultati?.firstOrNull() ?: return@withContext null
                prvi.latitude to prvi.longitude
            } catch (e: Exception) {
                android.util.Log.e("CijenaService", "Geokodiranje nije uspjelo za '$adresa'", e)
                null
            }
        }

    // Vraća udaljenost vožnje u kilometrima (OSRM daje metre), ili null ako zahtjev ne uspije
    private suspend fun pozovOsrmUdaljenost(
        odLat: Double, odLng: Double,
        doLat: Double, doLng: Double
    ): Double? = withContext(Dispatchers.IO) {
        try {
            // OSRM prima koordinate u redoslijedu dužina, širina
            val urlStr = "https://router.project-osrm.org/route/v1/driving/" +
                    "$odLng,$odLat;$doLng,$doLat?overview=false"
            val conn = URL(urlStr).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("User-Agent", "com.example.taxi/1.0")

            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val response = reader.readText()
            reader.close()
            conn.disconnect()

            val routes = JSONObject(response).getJSONArray("routes")
            if (routes.length() == 0) return@withContext null

            routes.getJSONObject(0).getDouble("distance") / 1000.0
        } catch (e: Exception) {
            android.util.Log.e("CijenaService", "OSRM poziv nije uspio", e)
            null
        }
    }
}