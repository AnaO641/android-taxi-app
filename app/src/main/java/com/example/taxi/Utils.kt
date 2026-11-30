package com.example.taxi

import android.content.Context
import android.location.Geocoder
import android.util.Log
import org.osmdroid.util.GeoPoint
import java.util.*

// Funkcija koja pretvara koordinate u adresu
fun getAddressFromCoordinates(location: GeoPoint?, context: Context): String {
    return try {
        // Kreira Geocoder objekt sa lokalnim jezikom
        val geocoder = Geocoder(context, Locale.getDefault())

        // Ako lokacija nije dostupna, loguje grešku i vraća prazan string
        if (location == null) {
            Log.e("Geocoder", "Lokacija nije dostupna")
            return ""
        }

        // Dohvata listu adresa iz koordinata (maksimalno 1)
        val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)

        // Ako adresa postoji, formira string sa ulicom, brojem i gradom
        if (!addresses.isNullOrEmpty()) {
            val addr = addresses[0]
            val number = addr.subThoroughfare ?: ""  // kućni broj
            val street = addr.thoroughfare ?: ""     // ulica
            val city = addr.locality ?: addr.subAdminArea ?: ""  // grad ili manja administrativna oblast

            // Kombinuje samo neprazne dijelove u jedan string
            val result = listOf(street, number, city)
                .filter { it.isNotEmpty() }
                .joinToString(", ")

            // Ako je rezultat prazan, vraća "Nepoznata adresa"
            if (result.isNotEmpty()) result else "Nepoznata adresa"
        } else {
            "Nepoznata adresa"
        }
    } catch (e: Exception) {
        // Ako dođe do greške tokom geokodiranja, vraća "Nepoznata adresa"
        "Nepoznata adresa"
    }
}
