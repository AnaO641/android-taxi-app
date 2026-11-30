package com.example.taxi

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.system.measureTimeMillis

// Rezultat jednog testa: broj proračuna i vrijeme sekvencijalnog i paralelnog izvršavanja
data class RezultatTesta(
    val n: Int,
    val sekvencijalnoMs: Long,
    val paralelnoMs: Long
) {
    // Ubrzanje = sekvencijalno vrijeme / paralelno vrijeme
    val ubrzanje: Double
        get() = if (paralelnoMs > 0) sekvencijalnoMs.toDouble() / paralelnoMs else 0.0
}

/**
 * Služi samo za mjerenje u radu: izračunava cijene aerodromskih vožnji za
 * N adresa, prvo jednu po jednu, pa istovremeno, i poredi vremena.
 */
class BenchmarkViewModel(app: Application) : AndroidViewModel(app) {

    private val servis = CijenaService(app)

    // Fiksna lista adresa koja se ponavlja ako je N veće od njene dužine,
    // pa su svi testovi urađeni nad istim ulazom
    private val adrese = listOf(
        "Baščaršija, Sarajevo",
        "Ilidža, Sarajevo",
        "Trg Krajine, Banja Luka",
        "Mostar, Stari most",
        "Sarajevo City Centar, Sarajevo",
        "Gospodska ulica, Banja Luka",
        "Trebinje, centar",
        "Andrićgrad, Višegrad"
    )

    // Posljednji rezultat, indikator da test traje, i svi rezultati u ovoj sesiji
    var rezultat by mutableStateOf<RezultatTesta?>(null)
        private set
    var radi by mutableStateOf(false)
        private set
    var svi by mutableStateOf<List<RezultatTesta>>(emptyList())
        private set

    fun pokreni(n: Int) {
        // Ne dozvoljava dva testa istovremeno, jer bi uticali jedan na drugi
        if (radi) return
        viewModelScope.launch {
            radi = true

            val lista = List(n) { adrese[it % adrese.size] }

            // Zagrijavanje: prvi poziv je uvijek sporiji (konekcija, keš), pa se ne mjeri
            servis.izracunaj(lista[0], 1)


            // Sekvencijalno: proračuni jedan za drugim
            val seq = measureTimeMillis {
                for (a in lista) servis.izracunaj(a, 1)
            }
            // Paralelno: svi proračuni se pokreću odjednom, a semafor u CijenaService
            // ograničava da u isto vrijeme radi najviše 5
            val par = measureTimeMillis {
                coroutineScope {
                    lista.map { a -> async { servis.izracunaj(a, 1) } }.awaitAll()
                }
            }

            val r = RezultatTesta(n, seq, par)
            rezultat = r
            svi = svi + r

            android.util.Log.d("BENCHMARK", "N=$n seq=${seq}ms par=${par}ms ubrzanje=${"%.2f".format(r.ubrzanje)}x")
            radi = false
        }
    }
}