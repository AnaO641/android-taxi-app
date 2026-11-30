package com.example.taxi

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.lerp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon

/**
 * Glavni ekran taksiste: lista vožnji koje može preuzeti, prihvatanje i
 * završetak vožnje, odabir načina plaćanja, te prečice ka finansijama i recenzijama.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorporateEkran(
    taxiViewModel: TaxiViewModel,
    korisnikovTelefon: String,
    vozacSifra: String,
    onVratiSe: () -> Unit,
    onVoznjaZavrsena: (voznja: Voznja) -> Unit,
    onRecenzije: () -> Unit,
    onFinansije: () -> Unit
) {
    var vrijemeDoLokacijeInput by remember { mutableStateOf("") }
    var prikaziZaradu by remember { mutableStateOf(false) }
    var odabranaVoznja by remember { mutableStateOf<Voznja?>(null) }
    var porukaNedostupna by remember { mutableStateOf<String?>(null) }
    var imeVozaca by remember { mutableStateOf("") }
    var prezimeVozaca by remember { mutableStateOf("") }

    // Unos cijene, samo za hitne (brze) vožnje, jer im cijena nije unaprijed poznata
    var prikaziUnosCijeneDialog by remember { mutableStateOf(false) }
    var unesenaCijena by remember { mutableStateOf("") }
    var voznjaCijeKrajCijena by remember { mutableStateOf<Voznja?>(null) }

    // Odabir načina plaćanja i kartično plaćanje
    var prikaziNacinPlacanja by remember { mutableStateOf(false) }
    var prikaziKarticniDialog by remember { mutableStateOf(false) }
    var finalnaCijenaZaPlacanje by remember { mutableStateOf(0.0) }
    var voznjaCijeKrajNacin by remember { mutableStateOf<Voznja?>(null) }
    val jeAerodromska = odabranaVoznja?.tip == "AERODROMSKA"
    val firestore = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val minutes = vrijemeDoLokacijeInput.toIntOrNull()

    // Prihvatanje je moguće tek kad je izabrana slobodna vožnja i uneseno vrijeme dolaska
    // (kod aerodromskih vožnji vrijeme se ne unosi)
    val prihvatiEnabled = odabranaVoznja != null &&
            !odabranaVoznja!!.prihvacena &&
            (jeAerodromska || (minutes != null && minutes > 0))

    // Vožnju može završiti samo taksista koji ju je prihvatio
    val zavrsiEnabled = odabranaVoznja?.prihvacena == true &&
            odabranaVoznja?.vozacId == vozacSifra

    // Treperenje okvira za hitne vožnje
    val infiniteTransition = rememberInfiniteTransition(label = "hitna")
    val treperenjeAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "treperi"
    )

    // Pri otvaranju ekrana: postavlja šifru u ViewModel, pokreće praćenje vožnji i učitava ime vozača
    LaunchedEffect(Unit) {
        taxiViewModel.postaviSifru(vozacSifra)
        taxiViewModel.listenForActiveRides()

        firestore.collection("vozaci").document(vozacSifra)
            .get()
            .addOnSuccessListener { doc ->
                imeVozaca = doc.getString("ime") ?: ""
                prezimeVozaca = doc.getString("prezime") ?: ""
            }
    }

    // Dok je ekran otvoren, lokacija taksiste se na svakih 15 sekundi upisuje u bazu.
    // Brza vožnja po ovim koordinatama bira najbližeg taksistu.
    LaunchedEffect(Unit) {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        while (true) {
            if (ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    location?.let {
                        firestore.collection("vozaci").document(vozacSifra)
                            .set(
                                mapOf("lat" to it.latitude, "lng" to it.longitude),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                    }
                }
            }
            delay(15000)
        }
    }

    // Trenutno vrijeme se osvježava svakih 5 sekundi, da lista može primijetiti
    // kad istekne rezervacija za odabranog taksistu
    var sada by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            sada = System.currentTimeMillis()
        }
    }
    LaunchedEffect(taxiViewModel.nezavrseneVoznje) {
        val trenutna = odabranaVoznja ?: return@LaunchedEffect
        val uBazi = taxiViewModel.nezavrseneVoznje.find { it.id == trenutna.id }
        val preuzeoDrugi = uBazi != null && uBazi.prihvacena && uBazi.vozacId != vozacSifra
        if (preuzeoDrugi) {
            odabranaVoznja = null
            porukaNedostupna = "Vožnju je preuzeo drugi taksista."
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        // Oznaka uloge i ime taksiste
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(AccentPeach.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("VOZAČ", color = AccentPeach, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (imeVozaca.isNotEmpty()) {
                Text("$imeVozaca $prezimeVozaca", color = LightGray, fontSize = 14.sp)
            }
        }

        Text(
            text = "Narudžbe",
            color = AccentPeach,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )


        // Taksista vidi vožnje koje su slobodne ili odabrane za njega, svoje prihvaćene,
        // te one čija je rezervacija za drugog taksistu istekla.
        // Hitne vožnje idu na vrh, a zatim one sa većom cijenom.
        val voznjeZaPrikaz = taxiViewModel.nezavrseneVoznje
            .filter { v ->
                val istekla = v.vrijeme > 0 && sada - v.vrijeme > istekRezervacijeMs(v.tip)
                v.zeljenTaksistaSifra.isEmpty() ||
                        v.zeljenTaksistaSifra == vozacSifra ||
                        v.vozacId == vozacSifra ||
                        istekla
            }
            .sortedWith(compareByDescending<Voznja> { it.hitna }
                .thenByDescending { it.cijenaKM })

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(voznjeZaPrikaz) { voznja ->
                // Boja okvira i statusa: hitna je crvena, moja zelena, zauzeta siva, slobodna narandžasta
                val (borderBoja, statusBoja) = when {
                    voznja.hitna -> ErrorRed.copy(alpha = treperenjeAlpha + 0.5f) to ErrorRed
                    voznja.vozacId == vozacSifra && voznja.prihvacena -> SuccessGreen to SuccessGreen
                    voznja.prihvacena -> BorderMuted to BorderMuted
                    else -> AccentPeach.copy(alpha = 0.4f) to AccentPeach
                }
                val aerodromskaKartica = voznja.tip == "AERODROMSKA"
                val istaknuta = aerodromskaKartica && (!voznja.prihvacena || voznja.vozacId == vozacSifra)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .border(
                            if (istaknuta) 2.dp else 1.dp,
                            if (istaknuta) TaxiCream.copy(alpha = 0.85f) else borderBoja,
                            RoundedCornerShape(16.dp)
                        )
                        // Vožnju koju je prihvatio drugi taksista nije moguće otvoriti
                        .clickable {
                            if (!voznja.prihvacena || voznja.vozacId == vozacSifra) {
                                odabranaVoznja = voznja
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (istaknuta) lerp(GraphiteVariant, TaxiCream, 0.08f) else GraphiteVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (aerodromskaKartica) "Aerodromska vožnja" else "Nova vožnja",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = if (istaknuta) TaxiCream else AccentPeach
                            )

                            Text(
                                text = when {
                                    voznja.vozacId == vozacSifra && voznja.prihvacena -> "Moja"
                                    voznja.prihvacena -> "Zauzeto"
                                    else -> "Slobodno"
                                },
                                color = statusBoja,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Telefon: ${voznja.telefon}", color = LightGray)
                        Text("Start: ${voznja.startLokacija}", color = LightGray)
                        Text("Destinacija: ${voznja.destinacija}", color = LightGray)

                        if (!voznja.opis.isNullOrEmpty()) {
                            Text(
                                "Opis: ${voznja.opis}",
                                color = AccentPeach,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Putnik je u aplikaciji označio da treba pomoć
                        if (voznja.trebaAsistenciju) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        SuccessGreen.copy(alpha = 0.15f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Putnik treba asistenciju",
                                    color = SuccessGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Text("Cijena: %.2f KM".format(voznja.cijenaKM), color = LightGray)
                        if (voznja.brojKofera > 0) {
                            Text(
                                "Kofera: ${voznja.brojKofera}, doplata ${"%.2f".format(voznja.brojKofera * DOPLATA_PO_KOFERU)} KM uračunata u cijenu",
                                color = AccentPeach,
                                fontSize = 12.sp
                            )
                        }

                        if (voznja.zeljenTaksistaSifra == vozacSifra && !voznja.hitna) {
                            Text(
                                "Korisnik Vas je odabrao!",
                                color = AccentPeach,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        // Panel za odabranu vožnju: prihvati, odbij ili završi
        odabranaVoznja?.let { voznja ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState())
                    .background(GraphiteVariant, RoundedCornerShape(16.dp))
                    .padding(16.dp),
            ) {
                if (voznja.prihvacena && voznja.vozacId != vozacSifra) {
                    Text(
                        "Ovu vožnju je prihvatio drugi taksista.",
                        color = AccentPeach,
                        fontWeight = FontWeight.Medium
                    )
                    Button(
                        onClick = { odabranaVoznja = null },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkGray),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Zatvori", color = LightGray)
                    }
                } else {
                    if (!voznja.prihvacena) {
                        if (jeAerodromska) {
                            Text(
                                "Aerodromska vožnja — preuzimanje nakon slijetanja leta",
                                color = AccentPeach,
                                fontSize = 13.sp
                            )
                        } else {
                            OutlinedTextField(
                                value = vrijemeDoLokacijeInput,
                                onValueChange = { vrijemeDoLokacijeInput = it },
                                label = { Text("Za koliko minuta stižete?", color = AccentPeach) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = LightGray,
                                    unfocusedTextColor = LightGray,
                                    cursorColor = AccentPeach,
                                    focusedContainerColor = GraphiteVariant,
                                    unfocusedContainerColor = GraphiteVariant,
                                    focusedIndicatorColor = AccentPeach,
                                    unfocusedIndicatorColor = BorderMuted,
                                    focusedLabelColor = AccentPeach,
                                    unfocusedLabelColor = LightGray
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!voznja.prihvacena) {
                            // Prihvatanje ide kroz transakciju u ViewModel-u, pa samo jedan taksista može preuzeti vožnju
                            Button(
                                onClick = {
                                    val nedostupna: (String) -> Unit = { poruka ->
                                        odabranaVoznja = null          // gasi panel sa opcijama
                                        porukaNedostupna = poruka      // pali dijalog
                                    }
                                    if (jeAerodromska) {
                                        taxiViewModel.prihvatiVoznju(
                                            voznja, null, vozacSifra,
                                            onNedostupna = nedostupna
                                        )
                                    } else {
                                        minutes?.let { min ->
                                            taxiViewModel.prihvatiVoznju(
                                                voznja, min, vozacSifra,
                                                onNedostupna = nedostupna
                                            )
                                        }
                                    }
                                },
                                enabled = prihvatiEnabled,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentPeach,
                                    disabledContainerColor = DarkGray
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Prihvati", color = Graphite, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = {
                                odabranaVoznja?.let { taxiViewModel.odbijVoznju(it) }
                                odabranaVoznja = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkGray),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Odbij", color = LightGray)
                        }
                    }

                    // Završetak vožnje: za hitnu se prvo unosi cijena, za regularnu odmah način plaćanja
                    Button(
                        onClick = {
                            odabranaVoznja?.let { v ->
                                if (v.hitna) {
                                    voznjaCijeKrajCijena = v
                                    prikaziUnosCijeneDialog = true
                                } else {
                                    voznjaCijeKrajNacin = v
                                    finalnaCijenaZaPlacanje = v.cijenaKM
                                    prikaziNacinPlacanja = true
                                }
                            }
                        },
                        enabled = zavrsiEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (zavrsiEnabled) AccentPeach else DarkGray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Završi vožnju",
                            color = if (zavrsiEnabled) Graphite else LightGray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (voznja.hitna) {
                    Text(
                        "HITNA VOŽNJA",
                        color = ErrorRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
        porukaNedostupna?.let { poruka ->
            AlertDialog(
                onDismissRequest = { porukaNedostupna = null },
                containerColor = GraphiteVariant,
                title = {
                    Text("Vožnja nije dostupna", color = AccentPeach, fontWeight = FontWeight.Bold)
                },
                text = { Text(poruka, color = LightGray) },
                confirmButton = {
                    TextButton(onClick = { porukaNedostupna = null }) {
                        Text("U redu", color = AccentPeach, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // Dijalozi pri završetku vožnje

        // 1. Unos cijene (samo za hitne vožnje), taksista ne može zatvoriti dijalog bez unosa
        if (prikaziUnosCijeneDialog) {
            AlertDialog(
                onDismissRequest = { },
                containerColor = GraphiteVariant,
                title = {
                    Text("Unesi zaradu", color = AccentPeach, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Unesite dogovorenu cijenu vožnje:", color = LightGray)
                        OutlinedTextField(
                            value = unesenaCijena,
                            onValueChange = { unesenaCijena = it },
                            label = { Text("Cijena u KM", color = AccentPeach) },
                            placeholder = { Text("npr. 8.50", color = BorderMuted) },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = LightGray,
                                unfocusedTextColor = LightGray,
                                cursorColor = AccentPeach,
                                focusedContainerColor = GraphiteVariant,
                                unfocusedContainerColor = GraphiteVariant,
                                focusedIndicatorColor = AccentPeach,
                                unfocusedIndicatorColor = BorderMuted,
                                focusedLabelColor = AccentPeach,
                                unfocusedLabelColor = LightGray
                            )
                        )
                        Text("Startna cijena: 3.00 KM · 1 km = 2 KM", color = BorderMuted, fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val cijena = unesenaCijena.toDoubleOrNull()
                            if (cijena != null && cijena > 0) {
                                // Cijena se pamti i prelazi se na odabir načina plaćanja
                                finalnaCijenaZaPlacanje = cijena
                                voznjaCijeKrajNacin = voznjaCijeKrajCijena
                                prikaziUnosCijeneDialog = false
                                prikaziNacinPlacanja = true
                                unesenaCijena = ""
                                voznjaCijeKrajCijena = null
                            }
                        }
                    ) {
                        Text("Potvrdi", color = AccentPeach, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { }, enabled = false) {
                        Text("Bez promjene", color = BorderMuted)
                    }
                }
            )
        }

        // 2. Način plaćanja: gotovina odmah završava vožnju, a kartica otvara kartično plaćanje
        if (prikaziNacinPlacanja) {
            AlertDialog(
                onDismissRequest = { },
                containerColor = GraphiteVariant,
                title = {
                    Text("Način plaćanja", color = AccentPeach, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Iznos: %.2f KM".format(finalnaCijenaZaPlacanje),
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Kako je korisnik platio?", color = LightGray, fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    prikaziNacinPlacanja = false
                                    voznjaCijeKrajNacin?.let { v ->
                                        taxiViewModel.zavrsiVoznju(
                                            voznja = v,
                                            unesenaCijena = finalnaCijenaZaPlacanje,
                                            nacinPlacanja = "KES"
                                        )
                                        onVoznjaZavrsena(v)
                                        odabranaVoznja = null
                                    }
                                    voznjaCijeKrajNacin = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Gotovina", color = Color.White, fontSize = 13.sp)
                                }
                            }
                            Button(
                                onClick = {
                                    prikaziNacinPlacanja = false
                                    prikaziKarticniDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF185FA5)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Kartica", color = Color.White, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = { }
            )
        }

        // 3. Kartično plaćanje, završava vožnju tek kad je plaćanje uspješno
        if (prikaziKarticniDialog) {
            KarticnoPlacanje(
                iznos = finalnaCijenaZaPlacanje,
                korisnikTelefon = voznjaCijeKrajNacin?.telefon ?: "",
                onUspjesno = {
                    prikaziKarticniDialog = false
                    voznjaCijeKrajNacin?.let { v ->
                        taxiViewModel.zavrsiVoznju(
                            voznja = v,
                            unesenaCijena = finalnaCijenaZaPlacanje,
                            nacinPlacanja = "KARTICA"
                        )
                        onVoznjaZavrsena(v)
                        odabranaVoznja = null
                    }
                    voznjaCijeKrajNacin = null
                },
                onOdustani = {
                    prikaziKarticniDialog = false
                    prikaziNacinPlacanja = true
                }
            )
        }

        Divider(color = BorderMuted, thickness = 1.dp)

        if (prikaziZaradu) {
            Text(
                text = "Dnevna zarada: ${"%.2f".format(taxiViewModel.dnevnaZarada)} KM",
                color = LightGray,
                fontWeight = FontWeight.Bold
            )
        }

        // Donja traka: nazad, finansije i recenzije
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            DonjaAkcija(ikona = Icons.AutoMirrored.Filled.ArrowBack, naslov = "Nazad", modifier = Modifier.weight(1f), onClick = onVratiSe)
            DonjaAkcija(ikona = Icons.Default.AccountBalanceWallet, naslov = "Finansije", modifier = Modifier.weight(1f), istaknuto = true, onClick = onFinansije)
            DonjaAkcija(ikona = Icons.Default.Star, naslov = "Recenzije", modifier = Modifier.weight(1f), onClick = onRecenzije)
        }
    }
}

// Dugme sa ikonom i nazivom za donju traku, "istaknuto" ga boji akcentnom bojom
@Composable
private fun DonjaAkcija(
    ikona: ImageVector,
    naslov: String,
    modifier: Modifier = Modifier,
    istaknuto: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .background(
                if (istaknuto) AccentPeach.copy(alpha = 0.15f) else GraphiteVariant,
                RoundedCornerShape(12.dp)
            )
            .border(1.dp, if (istaknuto) AccentPeach else BorderMuted, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = ikona,
            contentDescription = null,
            tint = if (istaknuto) AccentPeach else LightGray,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = naslov,
            color = if (istaknuto) AccentPeach else LightGray,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Simulirano kartično plaćanje (demo). Provjerava da li putnik ima sačuvanu
 * karticu, pa nakon kratke pauze od 2 sekunde prikazuje uspješno plaćanje.
 * Prava naplata se ne obavlja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KarticnoPlacanje(
    iznos: Double,
    korisnikTelefon: String,
    onUspjesno: () -> Unit,
    onOdustani: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val firestore = FirebaseFirestore.getInstance()

    var obrada by remember { mutableStateOf(false) }
    var uspjesno by remember { mutableStateOf(false) }
    var karticaPronadjena by remember { mutableStateOf<Boolean?>(null) } // null = još učitava
    var zadnje4 by remember { mutableStateOf("") }

    // Provjerava da li putnik ima sačuvanu karticu, a ako ima, odmah pokreće "obradu"
    LaunchedEffect(korisnikTelefon) {
        firestore.collection("korisnici").document(korisnikTelefon)
            .get()
            .addOnSuccessListener { doc ->
                val ima = doc.getBoolean("karticaSacuvana") ?: false
                zadnje4 = doc.getString("karticaPoslednje4") ?: ""
                karticaPronadjena = ima
                if (ima) {
                    obrada = true
                    scope.launch {
                        delay(2000)
                        obrada = false
                        uspjesno = true
                    }
                }
            }
            .addOnFailureListener {
                karticaPronadjena = false
            }
    }


    ModalBottomSheet(
        // Dok traje obrada, panel se ne može zatvoriti
        onDismissRequest = { if (!obrada) onOdustani() },
        sheetState = sheetState,
        containerColor = GraphiteVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                // Učitavanje podataka o kartici
                karticaPronadjena == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = AccentPeach)
                        Text("Provjera kartice...", color = LightGray, fontSize = 14.sp)
                    }
                }

                // Kartica postoji: prvo obrada, zatim poruka o uspjehu
                karticaPronadjena == true -> {
                    if (obrada) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color(0xFF185FA5))
                            Text(
                                "Obrađujem plaćanje...",
                                color = LightGray,
                                fontSize = 14.sp
                            )
                            Text(
                                "Kartica •••• $zadnje4",
                                color = BorderMuted,
                                fontSize = 12.sp
                            )
                        }
                    } else if (uspjesno) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                "Plaćanje uspješno!",
                                color = SuccessGreen,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "%.2f KM naplaćeno karticom".format(iznos),
                                color = LightGray,
                                fontSize = 15.sp
                            )
                            Text(
                                "Kartica •••• $zadnje4",
                                color = BorderMuted,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onUspjesno() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuccessGreen
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Završi vožnju",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Putnik nema sačuvanu karticu
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = AccentPeach,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            "Korisnik nema sačuvanu karticu",
                            color = AccentPeach,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Korisnik mora dodati karticu u svojoj aplikaciji prije plaćanja.",
                            color = LightGray,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onOdustani() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkGray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Nazad", color = LightGray)
                        }
                    }
                }
            }
        }
    }
}