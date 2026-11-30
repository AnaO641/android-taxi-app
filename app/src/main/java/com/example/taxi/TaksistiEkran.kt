package com.example.taxi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Person

// Podaci o taksisti koji su potrebni za prikaz u listi i za rezervaciju.
// sifra je ID dokumenta u kolekciji "vozaci" i njome se taksista kasnije upisuje u vožnju.
data class TaksistaPodaci(
    val sifra: String = "",
    val ime: String = "",
    val prezime: String = "",
    val brojVozila: String = "",
    val dostupan: Boolean = true
)

/**
 * Ekran na kojem korisnik bira željenog taksistu (npr. za aerodromsku rezervaciju).
 * Prikazuju se samo taksisti koji u tom trenutku nemaju prihvaćenu, a nezavršenu vožnju.
 * Izbor se vraća pozivaocu preko onTaksistaOdabran, a onVratiSe zatvara ekran bez izbora.
 */
@Composable
fun TaksistiEkran(
    onTaksistaOdabran: (TaksistaPodaci) -> Unit,
    onVratiSe: () -> Unit
) {
    val firestore = FirebaseFirestore.getInstance()
    var taksisti by remember { mutableStateOf<List<TaksistaPodaci>>(emptyList()) }
    var ucitavanje by remember { mutableStateOf(true) }

    // LaunchedEffect(Unit): izvršava se samo jednom, kad se ekran prvi put prikaže,
    // a ne pri svakom ponovnom iscrtavanju
    LaunchedEffect(Unit) {
        // Dohvati sve taksiste
        firestore.collection("vozaci")
            .get()
            .addOnSuccessListener { vozaciSnapshot ->
                val sviVozaci = vozaciSnapshot.documents.mapNotNull { doc ->
                    // Dokument bez imena se preskače
                    val ime = doc.getString("ime") ?: return@mapNotNull null
                    TaksistaPodaci(
                        sifra = doc.id,
                        ime = ime,
                        prezime = doc.getString("prezime") ?: "",
                        brojVozila = doc.getString("brojVozila") ?: "",
                        dostupan = true
                    )
                }

                // Dohvati aktivne vožnje
                firestore.collection("voznje")
                    .whereEqualTo("prihvacena", true)
                    .whereEqualTo("zavrsena", false)
                    .get()
                    .addOnSuccessListener { voznjeSnapshot ->
                        val zauzetiVozaci = voznjeSnapshot.documents
                            .mapNotNull { it.getString("vozacId") }
                            .toSet()

                        // Filtriraj samo dostupne
                        taksisti = sviVozaci.filter {
                            it.sifra !in zauzetiVozaci
                        }
                        ucitavanje = false
                    }
                    .addOnFailureListener { ucitavanje = false }
            }
            .addOnFailureListener {
                ucitavanje = false
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Dostupni taksisti",
            color = TaxiYellow,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Odaberite željenog taksistu ili se vratite za automatski odabir",
            color = LightGray,
            fontSize = 13.sp
        )

        // Ekran ima tri stanja: učitavanje, prazna lista i lista taksista
        if (ucitavanje) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TaxiYellow)
            }
        } else if (taksisti.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = GraphiteVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalTaxi,
                        contentDescription = null,
                        tint = BorderMuted,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Trenutno nema dostupnih taksista...",
                        color = LightGray,
                        fontSize = 15.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Pokušajte malo kasnije.",
                        color = DarkGray,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            // LazyColumn iscrtava samo kartice koje su trenutno vidljive, pa je lista brza i kad je dugačka
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(taksisti) { taksista ->

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = GraphiteVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Krug sa ikonom osobe
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(AccentPeach.copy(alpha = 0.15f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = AccentPeach,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${taksista.ime} ${taksista.prezime}",
                                    color = LightGray,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocalTaxi,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(taksista.brojVozila, color = TextMuted, fontSize = 13.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(SuccessGreen, CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Dostupan", color = SuccessGreen, fontSize = 12.sp)
                                }
                            }

                            Button(
                                onClick = { onTaksistaOdabran(taksista) },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPeach),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Odaberi", color = Graphite, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onVratiSe,
            colors = ButtonDefaults.buttonColors(containerColor = DarkGray),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Nazad", color = LightGray)
        }
    }
}