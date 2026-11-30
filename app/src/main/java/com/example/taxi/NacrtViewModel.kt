package com.example.taxi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel

/**
 * Čuva nedovršene unose sa ekrana za naručivanje (nacrte).
 * Podaci su u ViewModel-u, pa ostaju sačuvani kad se ekran rotira
 * ili korisnik pređe na drugi ekran i vrati se nazad.
 */
class NacrtViewModel : ViewModel() {

    // Obična vožnja
    var destinacija by mutableStateOf(TextFieldValue(""))
    var opis by mutableStateOf(TextFieldValue(""))

    // Aerodromska rezervacija
    var brojLeta by mutableStateOf("")
    var aerodromDestinacija by mutableStateOf("")
    var vrijemeSlijetanja by mutableStateOf<Long?>(null) // vrijeme u ms, null dok nije uneseno
    var brojKofera by mutableStateOf(0)

    // Briše unos obične vožnje, poziva se nakon što je vožnja poslata
    fun ocistiVoznju() {
        destinacija = TextFieldValue("")
        opis = TextFieldValue("")
    }

    // Briše unos aerodromske rezervacije, poziva se nakon što je rezervacija poslata
    fun ocistiAerodrom() {
        brojLeta = ""
        aerodromDestinacija = ""
        vrijemeSlijetanja = null
        brojKofera = 0
    }
}