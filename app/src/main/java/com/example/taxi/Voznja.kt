package com.example.taxi

/**
 * Jedna vožnja onako kako je aplikacija koristi na ekranu.
 * Pravi se iz Firestore dokumenta u kolekciji "voznje" (mapiranje je u
 * TaxiViewModel.listenForActiveRides), pa se neka polja zovu drugačije
 * nego u bazi: startLokacija = "lokacijaPolaska", destinacija = "lokacijaDolaska",
 * cijenaKM = "cijena", udaljenostM = "udaljenost".
 */
data class Voznja(
    val id: String = "",                  // ID Firestore dokumenta vožnje
    val telefon: String = "",             // Broj telefona korisnika
    val startLokacija: String = "",       // Lokacija polaska
    val destinacija: String = "",         // Lokacija dolaska
    val udaljenostM: Double,              // Udaljenost vožnje u metrima
    val cijenaKM: Double = 0.0,           // Cijena vožnje u KM
    var prihvacena: Boolean = false,      // Da li je vožnja prihvaćena od strane taksiste
    var zavrsena: Boolean = false,        // Da li je vožnja završena
    val otkazana: Boolean = false,        // Da li je vožnja otkazana
    val vrijemeDoLokacijeMin: Int? = null,// Procijenjeno vrijeme dolaska taksiste u minutama
    val opis: String? = null,              // Dodatni opis vožnje (opcionalno)
    // Podaci o taksisti koji je prihvatio vožnju; prazni dok je niko ne preuzme
    val imeVozaca: String = "",
    val prezimeVozaca: String = "",
    val brojVozila: String = "",
    val vozacId: String = "",             // Šifra taksiste koji je prihvatio vožnju (ista kao ID u kolekciji "vozaci")
    val zeljenTaksistaSifra: String = "", // Šifra taksiste za kog je vožnja rezervisana; prazno = može bilo ko
    val hitna: Boolean = false,           // true za brzu vožnju
    val tip: String = "REGULARNA",        // Vrsta vožnje: "REGULARNA", "BRZA" ili "AERODROMSKA"
    val trebaAsistenciju: Boolean = false,// Da li putnik treba pomoć pri ulasku/izlasku
    val rezervacijaId: String = "",       // Za aerodromske vožnje: ID originalne rezervacije
    val brojKofera: Int = 0,              // Za aerodromske vožnje: koliko kofera putnik nosi
    val vrijeme: Long = 0L,               // Kada je vožnja kreirana (milisekunde); služi za istek rezervacije
)