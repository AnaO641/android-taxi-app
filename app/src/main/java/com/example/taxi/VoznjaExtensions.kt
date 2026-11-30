package com.example.taxi

// Ekstenzije za  tekst statusa vožnje
fun Voznja.statusPrihvacena(): String = if (prihvacena) "Prihvaćena" else "Odbijena" //da umjesto TRUE taksisti pise PRIHVACENA
fun Voznja.statusZavrsena(): String = if (zavrsena) "Završena" else "U toku"
