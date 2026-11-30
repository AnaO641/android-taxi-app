package com.example.taxi

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Jedna vožnja iz istorije taksiste, onoliko podataka koliko treba za finansije
data class VoznjaIstorija(
    val cijena: Double = 0.0,
    val lokacijaPolaska: String = "",
    val lokacijaDolaska: String = "",
    val vrijeme: Long = 0L,
    val tip: String = "REGULARNA"
)

/**
 * Finansijski pregled taksiste: zarada, broj vožnji i prosječna cijena za
 * odabrani period (danas, sedmica, mjesec), uz listu vožnji i dijeljenje izvještaja.
 */
@Composable
fun FinansijskiEkran(
    vozacSifra: String,
    dnevnaZarada: Double,
    onVratiSe: () -> Unit
) {
    val firestore = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var istorija by remember { mutableStateOf<List<VoznjaIstorija>>(emptyList()) }
    var ucitavanje by remember { mutableStateOf(true) }
    // Ime vozača i vozilo se dohvataju iz baze, ovo su privremene vrijednosti
    var imeVozaca by remember { mutableStateOf("Učitavanje...") }
    var brojVozila by remember { mutableStateOf("...") }

    // Odabrani period za prikaz
    var izabraniFilter by remember { mutableStateOf("Danas") }
    val filteri = listOf("Danas", "Sedmica", "Mjesec")


    // Ime i vozilo vozača, učitava se jednom
    LaunchedEffect(vozacSifra) {
        if (vozacSifra.isEmpty()) return@LaunchedEffect
        try {
            val vozacDoc = firestore.collection("vozaci").document(vozacSifra).get().await()
            if (vozacDoc.exists()) {
                imeVozaca = vozacDoc.getString("ime") ?: "Nepoznat vozač"
                brojVozila = vozacDoc.getString("brojVozila") ?: "TX-000"
            }
        } catch (e: Exception) {
            Log.e("PROVJERA", "Greška pri učitavanju vozača: ${e.message}")
        }
    }

    // Istorija se prati u realnom vremenu, a osluškivač se gasi kad ekran nestane
    DisposableEffect(vozacSifra) {
        var registracija: ListenerRegistration? = null

        if (vozacSifra.isEmpty()) {
            ucitavanje = false
        } else {
            registracija = firestore.collection("istorijaVoznji")
                .whereEqualTo("vozacSifra", vozacSifra)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("PROVJERA", "Greška u bazi: ${error.message}")
                        ucitavanje = false
                        return@addSnapshotListener
                    }

                    snapshot?.let { querySnapshot ->
                        val povuceniPodaci = querySnapshot.documents.mapNotNull { doc ->
                            try {
                                VoznjaIstorija(
                                    cijena = (doc.get("cijena") as? Number)?.toDouble() ?: 0.0,
                                    lokacijaPolaska = doc.getString("lokacijaPolaska") ?: "Nepoznato",
                                    lokacijaDolaska = doc.getString("lokacijaDolaska") ?: "Nepoznato",
                                    vrijeme = (doc.get("vrijeme") as? Number)?.toLong() ?: 0L,
                                    tip = doc.getString("tip") ?: "REGULARNA"
                                )
                            } catch (e: Exception) {
                                null
                            }
                        }
                        istorija = povuceniPodaci.sortedByDescending { it.vrijeme }
                    }
                    ucitavanje = false
                }
        }

        onDispose { registracija?.remove() }
    }

    // Pravi tekstualni izvještaj i šalje ga preko sistemskog izbora aplikacije
    fun podijeliIzvjestaj(
        context: Context,
        lista: List<VoznjaIstorija>,
        filter: String,
        suma: Double,
        imeVozaca: String,
        brojVozila: String
    ) {
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val trenutnoVrijeme = sdf.format(Date())

        // Troškovi (gorivo, amortizacija) su procjena od 25% zarade, ne stvarna evidencija
        val troskovi = suma * 0.25
        val cistaZarada = suma - troskovi

        // U izvještaj ulazi samo prvih 20 vožnji, da poruka ne bude predugačka
        val listaVoznjiTekst = lista.take(20).mapIndexed { index, voznja ->
            "${index + 1}. ${voznja.lokacijaPolaska} ➔ ${"%.2f".format(voznja.cijena)} KM"
        }.joinToString("\n")

        val izvjestaj = """
        *IZVJEŠTAJ VOZAČA* 
        -------------------------------------------------
        ◇Vozač: $imeVozaca
        ◇Vozilo: $brojVozila
        ◇Period: $filter
        ◇Generisano: $trenutnoVrijeme
        -------------------------------------------------
        ◇UKUPNA ZARADA: ${"%.2f".format(suma)} KM
        ◇Procjena troškova (25%): ${"%.2f".format(troskovi)} KM
        ◇NETO ZARADA: ${"%.2f".format(cistaZarada)} KM
        -------------------------------------------------
        ◇BROJ VOŽNJI: ${lista.size}
        -------------------------------------------------
        ◇LISTA VOŽNJI:
        $listaVoznjiTekst
        ${if (lista.size > 20) "\n...i još ${lista.size - 20} vožnji" else ""}
        -------------------------------------------------
        *Hvala na povjerenju!* 
    """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, izvjestaj)
        }
        context.startActivity(Intent.createChooser(intent, "Pošalji izvještaj:"))
    }

    // Granice perioda: "danas" počinje u ponoć, sedmica je zadnjih 7 dana, a mjesec zadnjih 30
    val kalendar = Calendar.getInstance()
    kalendar.set(Calendar.HOUR_OF_DAY, 0)
    kalendar.set(Calendar.MINUTE, 0)
    kalendar.set(Calendar.SECOND, 0)
    val pocetakDanasnjegDana = kalendar.timeInMillis

    val pocetakSedmice = pocetakDanasnjegDana - (6 * 24 * 60 * 60 * 1000L)
    val pocetakMjeseca = pocetakDanasnjegDana - (29 * 24 * 60 * 60 * 1000L)

    val filtriranaIstorija = when (izabraniFilter) {
        "Danas" -> istorija.filter { it.vrijeme >= pocetakDanasnjegDana }
        "Sedmica" -> istorija.filter { it.vrijeme >= pocetakSedmice }
        "Mjesec" -> istorija.filter { it.vrijeme >= pocetakMjeseca }
        else -> istorija
    }


    // Statistika za odabrani period
    val ukupnaZarada = filtriranaIstorija.sumOf { it.cijena }
    val brojVoznji = filtriranaIstorija.size
    val prosjecnaCijena = if (brojVoznji > 0) ukupnaZarada / brojVoznji else 0.0




    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {


            // Naslov i dugme za dijeljenje izvještaja
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Finansije",
                        color = TaxiYellow,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(onClick = {
                        podijeliIzvjestaj(context, filtriranaIstorija, izabraniFilter, ukupnaZarada, imeVozaca, brojVozila)
                    }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = TaxiYellow
                        )
                    }
                }
            }

            // Izbor perioda
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteri.forEach { filter ->
                        val selektovano = izabraniFilter == filter
                        FilterChip(
                            selected = selektovano,
                            onClick = { izabraniFilter = filter },
                            label = { Text(filter) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TaxiYellow,
                                selectedLabelColor = Graphite,
                                containerColor = GraphiteVariant,
                                labelColor = LightGray
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                borderColor = if (selektovano) TaxiYellow else DarkGray,
                                enabled = true,
                                selected = selektovano
                            )
                        )
                    }
                }
            }

            // Tri kartice: ukupna zarada, broj vožnji i prosječna cijena
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = TaxiYellow.copy(alpha = 0.15f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                text = "${"%.2f".format(ukupnaZarada)} KM",
                                color = TaxiYellow,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Ukupno", color = LightGray, fontSize = 12.sp)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = SuccessGreen.copy(alpha = 0.15f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "$brojVoznji",
                                color = SuccessGreen,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Vožnji", color = LightGray, fontSize = 12.sp)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = OrangeAccent.copy(alpha = 0.15f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                text = "${"%.2f".format(prosjecnaCijena)} KM",
                                color = OrangeAccent,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Prosjek", color = LightGray, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Naslov liste vožnji
            item {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = 1.dp,
                    color = GraphiteVariant
                )
                Text(
                    "Zadnje vožnje",
                    color = TaxiYellow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            // Učitavanje, prazna lista ili lista vožnji
            if (ucitavanje) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = TaxiYellow)
                    }
                }
            } else if (filtriranaIstorija.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = GraphiteVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Nema vožnji za odabrani period.",
                                color = LightGray
                            )
                        }
                    }
                }
            } else {
                items(filtriranaIstorija) { voznja ->
                    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                    val datum = sdf.format(Date(voznja.vrijeme))

                    // Naziv, boja teksta i boja okvira zavise od tipa vožnje
                    val jeBrza = voznja.tip == "BRZA"
                    val jeAerodromska = voznja.tip == "AERODROMSKA"
                    val nazivTipa = when {
                        jeBrza -> "Brza vožnja"
                        jeAerodromska -> "Aerodromska vožnja"
                        else -> "Regularna vožnja"
                    }
                    val bojaTipa = when {
                        jeBrza -> ErrorRed
                        jeAerodromska -> TaxiCream
                        else -> LightGray
                    }

                    // Regularne vožnje nemaju okvir
                    val bojaOkvira = when {
                        jeBrza -> ErrorRed
                        jeAerodromska -> TaxiCream.copy(alpha = 0.85f)
                        else -> null
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (jeAerodromska) lerp(GraphiteVariant, TaxiCream, 0.08f) else GraphiteVariant
                        ),
                        border = bojaOkvira?.let { BorderStroke(2.dp, it) }
                    ) {
                        Row(modifier = Modifier.padding(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nazivTipa,
                                    color = bojaTipa,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(datum, color = TextMuted, fontSize = 11.sp)

                                Spacer(Modifier.height(10.dp))

                                // Polazak i destinacija, spojeni linijom
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Box(Modifier.size(8.dp).background(SuccessGreen, CircleShape))
                                        Box(Modifier.width(2.dp).height(16.dp).background(BorderMuted))
                                        Box(Modifier.size(8.dp).background(AccentPeach, CircleShape))
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(voznja.lokacijaPolaska, color = LightGray, fontSize = 13.sp, maxLines = 1)
                                        Text(voznja.lokacijaDolaska, color = LightGray, fontSize = 13.sp, maxLines = 1)
                                    }
                                }
                            }
                            Text(
                                text = "${"%.2f".format(voznja.cijena)} KM",
                                color = AccentPeach,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            // Povratak na ekran taksiste
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onVratiSe,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Nazad", color = LightGray, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}