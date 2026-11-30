package com.example.taxi

import AerodromskaRezervacija
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.material3.OutlinedButton
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightLand

/**
 * Profil korisnika: prikazuje broj telefona, dugme za novu aerodromsku rezervaciju
 * i listu korisnikovih rezervacija koja se osvježava u realnom vremenu.
 *
 * Stanje forme za rezervaciju (prikaziForma) i izabranog taksiste drži roditelj, a ne ovaj ekran,
 * da se ne izgube kad korisnik ode na ekran za izbor taksiste i vrati se.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfilEkran(
    telefon: String,
    prikaziForma: Boolean,
    onPrikaziFormaPromjena: (Boolean) -> Unit,
    odabranTaksista: TaksistaPodaci?,
    onOdaberiTaksistu: () -> Unit,
    onPonistitOdabirTaksiste: () -> Unit
) {

    var rezervacije by remember { mutableStateOf<List<AerodromskaRezervacija>>(emptyList()) }
    val firestore = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    var prikaziBenchmark by remember { mutableStateOf(false) }
    val bench: BenchmarkViewModel = viewModel()
    val taxiViewModel: TaxiViewModel = viewModel()

    // Snapshot listener: lista rezervacija se sama osvježi kad se nešto promijeni u bazi
    // (npr. rezervacija postane "aktivirana" ili taksista preuzme vožnju), bez ručnog osvježavanja.
    // Ponovo se pokreće samo ako se promijeni telefon.
    LaunchedEffect(telefon) {
        firestore.collection("aerodromske_rezervacije")
            .whereEqualTo("telefon", telefon)
            .addSnapshotListener { snapshot, _ ->
                rezervacije = snapshot?.documents
                    ?.mapNotNull { it.toObject(AerodromskaRezervacija::class.java) }
                    ?: emptyList()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(20.dp)
    ) {
        AppBedz(velicina = 56.dp, kruzno = true)
        Spacer(modifier = Modifier.height(12.dp))

        // Dugi pritisak na naslov otvara skriveni ekran sa mjerenjima (BenchmarkEkran),
        // namijenjen samo za eksperiment u radu
        Text(
            "Profil",
            color = AccentPeach,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.combinedClickable(
                onClick = {},
                onLongClick = { prikaziBenchmark = true }
            )
        )
        Text(telefon, color = LightGray, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))

        // Dugme za novu rezervaciju
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GraphiteVariant, RoundedCornerShape(14.dp))
                .border(1.dp, AccentPeach.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .clickable { onPrikaziFormaPromjena(true)}
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(AccentPeach.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FlightLand,
                    contentDescription = null,
                    tint = AccentPeach,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column {
                Text("Rezerviši prevoz sa aerodroma", color = AccentPeach, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Zakaži unaprijed za dolazni let", color = LightGray, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))


        // Razvojna dugmad, samo za testiranje i mjerenja u radu (u konačnoj verziji bi se uklonila).
        // Prvo dugme pokreće WorkManager odmah, bez čekanja 15 min.
        OutlinedButton(
            onClick = { TaxiApp.AerodromskiTest.pokreniOdmah(context) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Testiraj provjeru")
        }
        Spacer(modifier = Modifier.height(8.dp))
        // Drugo dugme mjeri paralelnu i sekvencijalnu brzu vožnju za fiksnu lokaciju putnika
        // koordinate su zadane u kodu da bi svako mjerenje bilo pod istim uslovima
        OutlinedButton(
            onClick = { taxiViewModel.benchmarkBrza(43.8214321, 18.3812014) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Benchmark brza vožnja")
        }

        if (rezervacije.isNotEmpty()) {
            Text("Moje rezervacije", color = LightGray, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(rezervacije) { rez ->
                    RezervacijaKartica(rez)
                }
            }
        }
    }

    // Forma i dijalog se crtaju preko ekrana samo dok su uključeni
    if (prikaziForma) {
        AerodromskaRezervacijaForm(
            telefon = telefon,
            odabranTaksista = odabranTaksista,
            onOdaberiTaksistu = onOdaberiTaksistu,
            onPonistitOdabirTaksiste = onPonistitOdabirTaksiste,
            onZatvori = { onPrikaziFormaPromjena(false) }
        )
    }
    if (prikaziBenchmark) {
        Dialog(
            onDismissRequest = { prikaziBenchmark = false },
            properties = DialogProperties(usePlatformDefaultWidth = false) // preko cijelog ekrana
        ) {
            BenchmarkEkran(vm = bench, onZatvori = { prikaziBenchmark = false })
        }
    }
}

/**
 * Kartica jedne rezervacije. Podaci o taksisti i cijena prikazuju se tek kad je rezervacija
 * aktivirana i taksista je preuzme; do tada se vidi samo status "Na čekanju".
 */
@Composable
private fun RezervacijaKartica(rezervacija: AerodromskaRezervacija) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .background(GraphiteVariant, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Let ${rezervacija.brojLeta}", color = AccentPeach, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            // Status iz baze ("cekanje"/"aktivirana") prevodi se u tekst za korisnika
            Text(
                when (rezervacija.status) {
                    "cekanje" -> "⏳ Na čekanju"
                    "aktivirana" -> "Aktivirana"
                    else -> rezervacija.status
                },
                color = if (rezervacija.status == "aktivirana") SuccessGreen else BorderMuted,
                fontSize = 12.sp
            )
        }
        Text("Destinacija: ${rezervacija.destinacija}", color = LightGray, fontSize = 13.sp)

        if (rezervacija.status == "aktivirana" && rezervacija.imeVozaca.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = BorderMuted.copy(alpha = 0.3f), thickness = 1.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${rezervacija.imeVozaca} ${rezervacija.prezimeVozaca}",
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("Vozilo: ${rezervacija.brojVozila}", color = LightGray, fontSize = 13.sp)
            Text(
                "Cijena: %.2f KM".format(rezervacija.cijena),
                color = AccentPeach,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
        if (rezervacija.brojKofera > 0) {
            Text("Kofera: ${rezervacija.brojKofera}", color = LightGray, fontSize = 12.sp)
        }
    }
}