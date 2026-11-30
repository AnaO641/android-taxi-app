package com.example.taxi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Ekran za mjerenje performansi (samo za potrebe rada): bira se broj rezervacija,
 * pokreće test iz BenchmarkViewModel-a i prikazuju rezultati i prosjeci.
 */
@Composable
fun BenchmarkEkran(vm: BenchmarkViewModel, onZatvori: () -> Unit) {
    // Broj rezervacija za test, slider daje decimalnu vrijednost pa se pri pokretanju zaokružuje
    var n by remember { mutableStateOf(10f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Analiza performansi", color = AccentPeach, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onZatvori) { Text("Zatvori", color = LightGray) }
        }

        Text(
            "Poređenje sekvencijalne i paralelne obrade proračuna cijene (geokodiranje + OSRM).",
            color = LightGray, fontSize = 13.sp
        )

        // Izbor broja rezervacija (5 do 20), onemogućen dok test traje
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(GraphiteVariant, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Text("Broj rezervacija: ${n.toInt()}", color = LightGray, fontSize = 14.sp)
            Slider(
                value = n,
                onValueChange = { n = it },
                valueRange = 5f..20f,
                steps = 14,
                enabled = !vm.radi,
                colors = SliderDefaults.colors(thumbColor = AccentPeach, activeTrackColor = AccentPeach)
            )
        }

        Button(
            onClick = { vm.pokreni(n.toInt()) },
            enabled = !vm.radi,
            colors = ButtonDefaults.buttonColors(containerColor = AccentPeach, disabledContainerColor = BorderMuted),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(
                if (vm.radi) "Mjerenje u toku..." else "Pokreni test",
                color = Graphite, fontWeight = FontWeight.Bold
            )
        }

        // Spinner koji se glatko vrti = glavna nit nije blokirana
        if (vm.radi) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = AccentPeach)
            }
        }

        // Posljednji rezultat, dvije trake čija je dužina srazmjerna vremenu
        vm.rezultat?.let { r ->
            val max = maxOf(r.sekvencijalnoMs, r.paralelnoMs).toFloat()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Posljednje mjerenje (N=${r.n})", color = AccentPeach, fontWeight = FontWeight.Bold)
                Traka("Sekvencijalno", r.sekvencijalnoMs, max, BorderMuted)
                Traka("Paralelno", r.paralelnoMs, max, SuccessGreen)
                Text(
                    "Ubrzanje: %.2fx".format(r.ubrzanje),
                    color = AccentPeach, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
            }
        }

        // Prosjeci po broju rezervacija. Ubrzanje se računa iz prosječnih vremena
        // (prosjek sekvencijalnih / prosjek paralelnih), ne kao prosjek pojedinačnih ubrzanja.
        // U zagradi je broj pokretanja za taj N.
        if (vm.svi.isNotEmpty()) {
            val grupe = vm.svi.groupBy { it.n }.toSortedMap()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Prosjeci po broju rezervacija", color = AccentPeach, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth()) {
                    Celija("N", true); Celija("Seq (ms)", true); Celija("Par (ms)", true); Celija("Ubrz.", true)
                }
                grupe.forEach { (broj, lista) ->
                    val seq = lista.map { it.sekvencijalnoMs }.average()
                    val par = lista.map { it.paralelnoMs }.average()
                    Row(Modifier.fillMaxWidth()) {
                        Celija("$broj (x${lista.size})")
                        Celija("%.0f".format(seq))
                        Celija("%.0f".format(par))
                        Celija("%.2fx".format(if (par > 0) seq / par else 0.0))
                    }
                }
            }
        }
    }
}

// Horizontalna traka čija je širina srazmjerna vremenu u odnosu na najduže
@Composable
private fun Traka(naziv: String, ms: Long, max: Float, boja: Color) {
    Column {
        Text("$naziv: $ms ms", color = LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(if (max > 0) ms / max else 0f)
                .height(18.dp)
                .background(boja, RoundedCornerShape(6.dp))
        )
    }
}

// Ćelija tabele jednake širine, "naslov" je za zaglavlje
@Composable
private fun RowScope.Celija(tekst: String, naslov: Boolean = false) {
    Text(
        tekst,
        modifier = Modifier.weight(1f),
        color = if (naslov) AccentPeach else LightGray,
        fontSize = 13.sp,
        fontWeight = if (naslov) FontWeight.Bold else FontWeight.Normal
    )
}