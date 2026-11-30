package com.example.taxi

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalTaxi
import com.google.firebase.firestore.Query
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.draw.rotate

// Jedna završena vožnja iz kolekcije "istorijaVoznji"
data class IstorijaVoznje(
    val id: String = "",
    val lokacijaPolaska: String = "",
    val lokacijaDolaska: String = "",
    val cijena: Double = 0.0,
    val vrijeme: Long = 0L,
    val tip: String = "REGULARNA",
    val nacinPlacanja: String = "KES",
    val imeVozaca: String = "",
    val prezimeVozaca: String = "",
    val brojVozila: String = ""
)

/**
 * Prikazuje posljednjih 50 vožnji putnika (po broju telefona), sa ukupnom
 * statistikom na vrhu. Dodirom na karticu otvaraju se podaci o vozaču i vozilu.
 */
@Composable
fun IstorijaVoznjiEkran(
    telefon: String,
    onVratiSe: () -> Unit
) {
    val firestore = FirebaseFirestore.getInstance()
    var voznje by remember { mutableStateOf<List<IstorijaVoznje>>(emptyList()) }
    var ucitava by remember { mutableStateOf(true) }
    var greska by remember { mutableStateOf<String?>(null) }
    // Id kartice koja je trenutno otvorena, samo jedna može biti otvorena
    var expandovanId by remember { mutableStateOf<String?>(null) }

    // Statistika se računa iz učitane liste
    val ukupnoPotrošeno = voznje.sumOf { it.cijena }
    val ukupnoVoznji = voznje.size
    val karticomPlaceno = voznje.count { it.nacinPlacanja == "KARTICA" }


    // Jednokratno učitavanje istorije putnika, od najnovije vožnje
    LaunchedEffect(telefon) {
        firestore.collection("istorijaVoznji")
            .whereEqualTo("telefon", telefon)
            .orderBy("vrijeme", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { docs ->
                val ucitaneVoznje = docs.documents.mapNotNull { doc ->
                    try {
                        // Cijena može biti upisana kao cijeli ili decimalni broj, pa se čita kao Number
                        val cijenaBroj = doc.get("cijena") as? Number
                        IstorijaVoznje(
                            id = doc.id,
                            lokacijaPolaska = doc.getString("lokacijaPolaska") ?: "",
                            lokacijaDolaska = doc.getString("lokacijaDolaska") ?: "",
                            cijena = cijenaBroj?.toDouble() ?: 0.0,
                            vrijeme = doc.getLong("vrijeme") ?: 0L,
                            tip = doc.getString("tip") ?: "REGULARNA",
                            nacinPlacanja = doc.getString("nacinPlacanja") ?: "KES",
                            imeVozaca = doc.getString("imeVozaca") ?: "",
                            prezimeVozaca = doc.getString("prezimeVozaca") ?: "",
                            brojVozila = doc.getString("brojVozila") ?: ""
                        )
                    } catch (e: Exception) { null }
                }
                voznje = ucitaneVoznje.sortedByDescending { it.vrijeme }
                ucitava = false
            }
            .addOnFailureListener { e ->
                android.util.Log.e("ISTORIJA", "Greška: ${e.message}", e)
                greska = "Greška pri učitavanju istorije."
                ucitava = false
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Zaglavlje sa naslovom i dugmetom za povratak
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Istorija vožnji",
                    color = TaxiYellow,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    "Vaše prethodne vožnje",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
            TextButton(
                onClick = onVratiSe,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = TaxiYellow.copy(alpha = 0.08f)
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = AccentPeach,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Nazad", color = AccentPeach, fontSize = 13.sp)
            }
        }

        // Tri kartice: broj vožnji, ukupna potrošnja i broj vožnji plaćenih karticom
        if (!ucitava && voznje.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKartica(
                    vrijednost = "$ukupnoVoznji",
                    labela = "VOŽNJI",
                    modifier = Modifier.weight(1f)
                )
                StatKartica(
                    vrijednost = "%.2f KM".format(ukupnoPotrošeno),
                    labela = "UKUPNO",
                    modifier = Modifier.weight(1f),
                    manjiFont = true
                )
                StatKartica(
                    vrijednost = "$karticomPlaceno",
                    labela = "KARTICOM",
                    modifier = Modifier.weight(1f)
                )
            }

            // Tanka linija koja odvaja statistiku od liste
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                TaxiYellow.copy(alpha = 0.4f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Prikazuje se jedno od četiri stanja: učitavanje, greška, prazna lista ili lista vožnji
        when {
            ucitava -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = TaxiYellow)
                        Text("Učitavam istoriju...", color = Color.Gray, fontSize = 14.sp)
                    }
                }
            }

            greska != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(greska!!, color = ErrorRed, fontSize = 14.sp)
                }
            }

            voznje.isEmpty() -> {
                Box( modifier = Modifier
                    .size(88.dp)
                    .background(AccentPeach.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalTaxi,
                            contentDescription = null,
                            tint = AccentPeach,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            "Nemate još vožnji",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Vaše vožnje će se pojaviti ovdje.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            else -> {
                Text(
                    "NEDAVNE VOŽNJE",
                    color = Color(0xFF444444),
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Medium
                )

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(voznje) { voznja ->
                        val expanded = expandovanId == voznja.id
                        val rotacija by animateFloatAsState(if (expanded) 180f else 0f, label = "strelica")
                        val datumFormat = SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.getDefault())
                        val datumStr = datumFormat.format(Date(voznja.vrijeme))
                        // Oznaka i boja prema tipu vožnje
                        val (tipTekst, tipBoja) = when (voznja.tip) {
                            "BRZA" -> "Brza" to ErrorRed
                            "AERODROMSKA" -> "Aerodrom" to TaxiCream
                            else -> "Regularna" to Color(0xFFB8960C)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Aerodromske vožnje imaju dodatni okvir da se izdvoje
                                .then(
                                    if (voznja.tip == "AERODROMSKA")
                                        Modifier.border(1.dp, TaxiCream.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                    else Modifier
                                )
                                .clickable {
                                    expandovanId = if (expanded) null else voznja.id
                                },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF252528)),
                            elevation = CardDefaults.cardElevation(4.dp)
                        ) {
                            Column {
                                // Gornji dio kartice, uvijek vidljiv
                                Column(modifier = Modifier.padding(16.dp)) {

                                    // Datum, oznake i cijena
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column {
                                            Text(
                                                datumStr,
                                                color = Color(0xFF555555),
                                                fontSize = 11.sp
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Tip vožnje
                                                Box(
                                                    modifier = Modifier
                                                        .background(tipBoja.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(tipTekst, color = tipBoja, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                                }
                                                // Način plaćanja
                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            if (voznja.nacinPlacanja == "KARTICA")
                                                                Color(0xFF185FA5).copy(alpha = 0.15f)
                                                            else
                                                                Color(0xFF1B5E20).copy(alpha = 0.15f),
                                                            RoundedCornerShape(20.dp)
                                                        )
                                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        if (voznja.nacinPlacanja == "KARTICA") "Kartica" else "Gotovina",
                                                        color = if (voznja.nacinPlacanja == "KARTICA") Color(0xFF64B5F6) else Color(0xFF4CAF50),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            "%.2f KM".format(voznja.cijena),
                                            color = TaxiYellow,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    // Ruta: polazak i destinacija, spojeni linijom
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(top = 4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(SuccessGreen, RoundedCornerShape(4.dp))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(18.dp)
                                                    .background(
                                                        brush = Brush.verticalGradient(
                                                            colors = listOf(SuccessGreen, ErrorRed)
                                                        )
                                                    )
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(ErrorRed, RoundedCornerShape(4.dp))
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                voznja.lokacijaPolaska.ifEmpty { "Nepoznata lokacija" },
                                                color = Color(0xFFDDDDDD),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                voznja.lokacijaDolaska.ifEmpty { "Nepoznata destinacija" },
                                                color = Color(0xFFDDDDDD),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    // Strelica koja se okreće kad se kartica otvori
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = BorderMuted,
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .size(20.dp)
                                            .rotate(rotacija)
                                    )
                                }

                                // Detalji o vozaču i vozilu, vide se tek kad se kartica otvori
                                AnimatedVisibility(
                                    visible = expanded,
                                    enter = expandVertically(),
                                    exit = shrinkVertically()
                                ) {
                                    Column {
                                        HorizontalDivider(
                                            color = Color(0xFF2A2A2A),
                                            thickness = 1.dp
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF1A1A1C))
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (voznja.imeVozaca.isNotEmpty()) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "VOZAČ",
                                                        color = Color(0xFF555555),
                                                        fontSize = 10.sp,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                    Text(
                                                        "${voznja.imeVozaca} ${voznja.prezimeVozaca}",
                                                        color = Color(0xFFDDDDDD),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }
                                            if (voznja.brojVozila.isNotEmpty()) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "VOZILO",
                                                        color = Color(0xFF555555),
                                                        fontSize = 10.sp,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                    Text(
                                                        voznja.brojVozila,
                                                        color = Color(0xFFDDDDDD),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                }
                                            }

                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Mala kartica sa jednim brojem i oznakom, koristi se u statistici na vrhu
@Composable
fun StatKartica(
    vrijednost: String,
    labela: String,
    modifier: Modifier = Modifier,
    manjiFont: Boolean = false
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A2E)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                vrijednost,
                color = TaxiYellow,
                fontSize = if (manjiFont) 14.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
            Text(
                labela,
                color = Color(0xFF555555),
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            )
        }
    }
}