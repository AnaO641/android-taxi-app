package com.example.taxi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable

/**
 * Zajednički izgled polja za unos u formi za plaćanje karticom.
 * Boje su na jednom mjestu da svako polje (broj kartice, datum, CVV...) izgleda isto,
 * umjesto da se ista podešavanja ponavljaju u svakom polju.
 * TaxiYellow označava polje u fokusu, a siva polje koje nije aktivno.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun karticaFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = LightGray,
    unfocusedTextColor = LightGray,
    cursorColor = TaxiYellow,
    focusedContainerColor = GraphiteVariant,
    unfocusedContainerColor = GraphiteVariant,
    focusedIndicatorColor = TaxiYellow,
    unfocusedIndicatorColor = DarkGray,
    focusedLabelColor = TaxiYellow,
    unfocusedLabelColor = LightGray
)