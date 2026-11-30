package com.example.taxi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

/**
 * Ekran sa recenzijama jednog taksiste (vozacId je njegova šifra).
 * Gore se prikazuje prosječna ocjena sa brojem recenzija, a ispod lista pojedinačnih
 * recenzija, od najnovije do najstarije.
 */
@Composable
fun RecenzijeEkran(
    vozacId: String,
    onVratiSe: () -> Unit
) {
    val firestore = FirebaseFirestore.getInstance()
    // Recenzije se čuvaju kao obični Map-ovi (polja dokumenta), bez posebne klase
    var recenzije by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var ucitavanje by remember { mutableStateOf(true) }

    // Učitava se jednom, kad se ekran prvi put prikaže
    LaunchedEffect(Unit) {
        firestore.collection("recenzije")
            .whereEqualTo("vozacId", vozacId)
            .get()
            .addOnSuccessListener { snapshot ->
                val lista = mutableListOf<Map<String, Any>>()
                for (doc in snapshot.documents) {
                    val data = doc.data
                    if (data != null) {
                        lista.add(data)
                    }
                }
                // Sortiranje se radi ovdje, u aplikaciji, najnovije prvo
                recenzije = lista.sortedByDescending { (it["vrijeme"] as? Long) ?: 0L }
                ucitavanje = false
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
        // naslov
        Text(
            text = "Recenzije",
            color = TaxiYellow,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        // Prosječna ocjena
        if (recenzije.isNotEmpty()) {
            // Firestore brojeve vraća kao Long, pa se ocjena pretvara u Double radi prosjeka
            val prosjecna = recenzije.mapNotNull {
                (it["ocjena"] as? Long)?.toDouble()
            }.average()

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = GraphiteVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("%.1f".format(prosjecna), color = AccentPeach, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        // Puna zvjezdica za svaku cijelu ocjenu (prosjek zaokružen), ostale su prazne
                        Row {
                            repeat(5) { i ->
                                Icon(
                                    imageVector = if (i < prosjecna.roundToInt()) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    tint = AccentPeach,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text("${recenzije.size} recenzija", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        // lista recenzija; ekran ima tri stanja: učitavanje, nema recenzija, lista
        if (ucitavanje) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TaxiYellow)
            }
        } else if (recenzije.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nema recenzija.",
                    color = LightGray,
                    fontSize = 16.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(recenzije) { recenzija ->
                    val ocjena = (recenzija["ocjena"] as? Long)?.toInt() ?: 0
                    val komentar = recenzija["komentar"] as? String ?: ""
                    val telefon = recenzija["telefon"] as? String ?: ""

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = GraphiteVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Zvjezdice
                            Row {
                                repeat(5) { i ->
                                    Icon(
                                        imageVector = if (i < ocjena) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = null,
                                        tint = if (i < ocjena) TaxiYellow else BorderMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Komentar je opcion; bez njega se prikazuje "Bez komentara"
                            if (komentar.isNotEmpty()) {
                                Text(
                                    text = "\"$komentar\"",
                                    color = LightGray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            } else {
                                Text(
                                    text = "Bez komentara",
                                    color = DarkGray,
                                    fontSize = 14.sp
                                )
                            }
                            val vrijeme = (recenzija["vrijeme"] as? Long) ?: 0L
                            // remember: datum se formatira samo kad se vrijeme promijeni, ne pri svakom iscrtavanju
                            val datum = remember(vrijeme) {
                                SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(vrijeme))
                            }

                            // Telefon autora recenzije se djelimično sakriva radi privatnosti
                            // vide se samo prve tri i zadnje dvije cifre
                            Text(
                                text = "$datum · ${telefon.take(3)}•••${telefon.takeLast(2)}",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // nazad
        Button(
            onClick = onVratiSe,
            colors = ButtonDefaults.buttonColors(containerColor = OrangeAccent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Nazad", color = NavyBlue, fontWeight = FontWeight.Medium)
        }
    }
}