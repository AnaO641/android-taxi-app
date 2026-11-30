package com.example.taxi

import kotlin.math.*

/**
 * Udaljenost između dvije tačke na Zemlji u kilometrima, po Haversine formuli.
 * Vraća zračnu liniju , a ne dužinu stvarne rute cestom.
 * Zato je u aplikaciji samo rezerva kad OSRM ne odgovori.
 */
fun udaljenostKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0 // prosječni poluprečnik Zemlje u km

    // Razlike koordinata pretvaraju se u radijane jer trigonometrijske funkcije rade s radijanima
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)

    // Haversine: a je kvadrat polovine tetive između tačaka, a kosinusi uzimaju u obzir
    // da se meridijani sužavaju prema polovima
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)

    // Centralni ugao između tačaka pomnožen poluprečnikom daje dužinu luka
    return r * 2 * atan2(sqrt(a), sqrt(1 - a))
}