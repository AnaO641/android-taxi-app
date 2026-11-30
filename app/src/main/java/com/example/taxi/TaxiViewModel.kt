package com.example.taxi

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.measureTimeMillis

/**
 * Koliko dugo vožnja rezervisana za određenog taksistu važi samo za njega.
 * Poslije isteka vožnju može preuzeti bilo koji taksista.
 * Aerodromske rezervacije imaju duži rok (15 min) nego obične vožnje (2 min).
 */
fun istekRezervacijeMs(tip: String): Long =
    if (tip == "AERODROMSKA") 15 * 60 * 1000L else 2 * 60 * 1000L
class VoznjaNedostupnaException(poruka: String) : Exception(poruka)
/**
 * Glavni ViewModel aplikacije: čuva stanje vožnji i dnevne zarade i sve operacije
 * nad Firestore bazom (kreiranje, prihvatanje, završavanje, otkazivanje vožnje).
 *
 * Stanje je napravljeno preko mutableStateOf, pa se Compose ekrani sami ponovo
 * iscrtaju kad se vrijednost promijeni.
 */

class TaxiViewModel : ViewModel() {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    // Zarada taksiste za današnji dan; mijenja se samo kroz funkcije u ovoj klasi
    var dnevnaZarada by mutableStateOf(0.0)
        private set

    // Datum zadnjeg resetovanja zarade, služi da se zarada vrati na 0 kad počne novi dan
    private var zadnjiDatumReset by mutableStateOf(getToday())

    // Vožnja koja je trenutno otvorena na ekranu korisnika/taksiste (ili null)
    var aktivnaVoznja by mutableStateOf<Voznja?>(null)
        private set

    // Sve vožnje koje još nisu završene i nisu otkazane; puni ih listener u listenForActiveRides()
    var nezavrseneVoznje by mutableStateOf<List<Voznja>>(emptyList())
        private set

    // Šifra prijavljenog taksiste; njome je označen njegov dokument u kolekciji "vozaci"
    var trenutnaSifra = ""
        private set

    fun postaviSifru(sifra: String) {
        trenutnaSifra = sifra
        dohvatiDnevnuZaraduIzBaze() // čim znamo ko je taksista, učitaj njegovu zaradu
    }

    private var listener: ListenerRegistration? = null

    init {
        dohvatiDnevnuZaraduIzBaze()
        listenForActiveRides()
    }

    private fun getToday(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    // Ako je počeo novi dan, zarada kreće ispočetka
    private fun provjeriResetZarade() {
        val danas = getToday()
        if (danas != zadnjiDatumReset) {
            dnevnaZarada = 0.0
            zadnjiDatumReset = danas
        }
    }

    // Učitava zaradu taksiste iz baze. Ako je sačuvani datum stariji od današnjeg,
    // zarada se računa kao 0. Ako dokument taksiste ne postoji, pravi se novi.
    private fun dohvatiDnevnuZaraduIzBaze() {
        if (trenutnaSifra.isEmpty()) return
        firestore.collection("vozaci").document(trenutnaSifra)
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val zarada = doc.getDouble("dnevnaZarada") ?: 0.0
                    val datumReset = doc.getString("zadnjiDatumReset") ?: getToday()
                    dnevnaZarada = if (datumReset == getToday()) zarada else 0.0
                    zadnjiDatumReset = getToday()
                } else {
                    firestore.collection("vozaci").document(trenutnaSifra)
                        .set(
                            mapOf(
                                "dnevnaZarada" to 0.0,
                                "zadnjiDatumReset" to getToday(),
                                "dostupan" to true
                            )
                        )
                    dnevnaZarada = 0.0
                    zadnjiDatumReset = getToday()
                }
            }
            .addOnFailureListener { e ->
                Log.e("TaxiViewModel", "Greška pri dohvaćanju dnevne zarade", e)
            }
    }

    private fun sacuvajDnevnuZaraduUBazu() {
        if (trenutnaSifra.isEmpty()) return
        firestore.collection("vozaci")
            .document(trenutnaSifra) // dokument taksiste je označen šifrom, ne userId
            .update(
                mapOf(
                    "dnevnaZarada" to dnevnaZarada,
                    "zadnjiDatumReset" to zadnjiDatumReset
                )
            )
    }

    // Dozvoljava novu vožnju samo ako nema aktivne, ili je prethodna završena/otkazana
    fun kreirajVoznju(novaVoznja: Voznja): Boolean {
        return if (aktivnaVoznja == null || aktivnaVoznja?.zavrsena == true || aktivnaVoznja?.otkazana == true) {
            aktivnaVoznja = novaVoznja
            true
        } else {
            false
        }
    }

    // Upisuje običnu vožnju u Firestore. Taksisti je vide preko snapshot listenera i mogu je prihvatiti.
    fun dodajVoznjuUBazu(
        telefon: String,
        lokacijaPolaska: String,
        lokacijaDolaska: String,
        udaljenost: Double,
        cijena: Double,
        opis: String? = null,
        zeljenTaksistaSifra: String = "",
        trebaAsistenciju: Boolean = false,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {}
    ) {
        val userId = auth.currentUser?.uid ?: run {
            onFailure("Korisnik nije prijavljen")
            return
        }

        // prihvacena/zavrsena/otkazana = false: nova vožnja čeka da je neko preuzme
        val voznja = hashMapOf(
            "userId" to userId,
            "telefon" to telefon,
            "lokacijaPolaska" to lokacijaPolaska,
            "lokacijaDolaska" to lokacijaDolaska,
            "udaljenost" to udaljenost,
            "cijena" to cijena,
            "vrijeme" to System.currentTimeMillis(),
            "prihvacena" to false,
            "zavrsena" to false,
            "otkazana" to false,
            "notifikacija" to "",
            "opis" to opis,
            "zeljenTaksistaSifra" to zeljenTaksistaSifra,
            "trebaAsistenciju" to trebaAsistenciju
        )

        firestore.collection("voznje")
            .add(voznja)
            .addOnSuccessListener {
                Log.d("TaxiViewModel", "Vožnja uspješno dodana.")
                onSuccess()
            }
            .addOnFailureListener { e ->
                Log.e("TaxiViewModel", "Greška pri dodavanju vožnje", e)
                onFailure(e.message ?: "Greška pri dodavanju vožnje")
            }
    }

    /**
     * Taksista prihvata vožnju. Prvo se dohvate njegovi podaci (ime, broj vozila), pa se
     * u Firestore transakciji provjeri da vožnju nije već preuzeo neko drugi i da nije
     * rezervisana za drugog taksistu (osim ako je rezervacija istekla). Transakcija
     * osigurava da vožnju dobije samo jedan taksista, čak i ako dvojica pritisnu "prihvati"
     * u istom trenutku.
     */
    fun prihvatiVoznju(
        voznja: Voznja,
        minute: Int?,
        vozacSifra: String,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {},
        onNedostupna: (String) -> Unit = {}
    ) {
        val docId = voznja.id ?: run {
            onFailure("ID vožnje nije pronađen")
            return
        }

        firestore.collection("vozaci").document(vozacSifra)
            .get()
            .addOnSuccessListener { vozacDoc ->
                val ime = vozacDoc.getString("ime") ?: ""
                val prezime = vozacDoc.getString("prezime") ?: ""
                val brojVozila = vozacDoc.getString("brojVozila") ?: ""

                // Za aerodromsku vožnju nema "stiže za X minuta", jer taksista čeka slijetanje
                val notifikacijaText = if (voznja.tip == "AERODROMSKA")
                    "Taksista je preuzeo vašu aerodromsku rezervaciju."
                else
                    "Taksista stiže za $minute minuta."

                val podaci = mutableMapOf<String, Any>(
                    "prihvacena" to true,
                    "notifikacija" to notifikacijaText,
                    "imeVozaca" to ime,
                    "prezimeVozaca" to prezime,
                    "brojVozila" to brojVozila,
                    "vozacId" to vozacSifra
                )
                if (minute != null) podaci["vrijemeDoLokacijeMin"] = minute

                val ref = firestore.collection("voznje").document(docId)

                // Provjere i upis idu u jednoj transakciji (sve ili ništa).
                // Izuzetak unutar transakcije prekida upis, a poruka ide taksisti kao greška.
                firestore.runTransaction { t ->
                    val snap = t.get(ref)
                    val vecPrihvacena = snap.getBoolean("prihvacena") ?: false
                    val zeljen = snap.getString("zeljenTaksistaSifra") ?: ""
                    val vrijeme = snap.getLong("vrijeme") ?: 0L
                    val tip = snap.getString("tip") ?: "REGULARNA"
                    val istekla = vrijeme > 0 &&
                            System.currentTimeMillis() - vrijeme > istekRezervacijeMs(tip)

                    if (vecPrihvacena) {
                        throw VoznjaNedostupnaException("Vožnju je već preuzeo drugi taksista.")
                    }
                    if (zeljen.isNotEmpty() && zeljen != vozacSifra && !istekla) {
                        throw VoznjaNedostupnaException("Ova vožnja je rezervisana za drugog taksistu.")
                    }
                    t.update(ref, podaci)
                }.addOnSuccessListener {
                    Log.d("TRANSAKCIJA", "USPJEH: vozač $vozacSifra je prihvatio vožnju $docId")
                    // Taksista je sada zauzet pa ga brza vožnja više neće birati
                    firestore.collection("vozaci").document(vozacSifra).update("dostupan", false)

                    aktivnaVoznja = voznja.copy(
                        prihvacena = true,
                        vrijemeDoLokacijeMin = minute ?: 0,
                        imeVozaca = ime,
                        prezimeVozaca = prezime,
                        brojVozila = brojVozila
                    )

                    // Podaci o vozaču upisuju se i u aerodromsku rezervaciju da ih korisnik vidi u svom prikazu
                    if (voznja.tip == "AERODROMSKA" && voznja.rezervacijaId.isNotEmpty()) {
                        firestore.collection("aerodromske_rezervacije")
                            .document(voznja.rezervacijaId)
                            .update(
                                mapOf(
                                    "imeVozaca" to ime,
                                    "prezimeVozaca" to prezime,
                                    "brojVozila" to brojVozila,
                                    "cijena" to voznja.cijenaKM
                                )
                            )
                    }
                    onSuccess()
                }.addOnFailureListener { e ->
                    Log.d("TRANSAKCIJA", "Odbijeno: ${e.message}")
                    if (e is VoznjaNedostupnaException || e.cause is VoznjaNedostupnaException) {
                        onNedostupna(e.message ?: "Vožnju je preuzeo drugi taksista.")
                    } else {
                        onFailure(e.message ?: "Greška pri prihvatanju vožnje")
                    }
                }
            }
            .addOnFailureListener { e ->
                onFailure(e.message ?: "Greška pri dohvaćanju podataka vozača")
            }
    }

    /**
     * Završava vožnju. Koraci idu jedan za drugim:
     * 1. korisniku se pošalje poruka sa konačnom cijenom,
     * 2. cijena se dodaje u dnevnu zaradu taksiste,
     * 3. vožnja se kopira u "istorijaVoznji",
     * 4. originalna vožnja se briše iz "voznje" (i aerodromska rezervacija, ako je bila),
     * 5. taksista se označava kao ponovo dostupan.
     * Ako neki korak kasnije padne, raniji su već izvršeni (nema zajedničke transakcije).
     */
    fun zavrsiVoznju(
        voznja: Voznja,
        unesenaCijena: Double? = null,
        nacinPlacanja: String = "KES",
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {}
    ) {
        val docId = voznja.id ?: run {
            onFailure("ID vožnje nije pronađen")
            return
        }

        // Taksista može ručno unijeti cijenu; ako nije, koristi se izračunata
        val finalnaCijena = unesenaCijena ?: voznja.cijenaKM

        firestore.collection("voznje").document(docId)
            .update(mapOf(
                "notifikacija" to "Vaša vožnja je završena. Cijena: %.2f KM".format(finalnaCijena),
                "finalnaCijena" to finalnaCijena
            ))
            .addOnSuccessListener {
                provjeriResetZarade()
                dnevnaZarada += finalnaCijena
                sacuvajDnevnuZaraduUBazu()

                if (aktivnaVoznja?.id == voznja.id) aktivnaVoznja = null

                // Sačuvaj u istoriju
                firestore.collection("istorijaVoznji").add(
                    mapOf(
                        "vozacSifra" to trenutnaSifra,
                        "cijena" to finalnaCijena,
                        "lokacijaPolaska" to voznja.startLokacija,
                        "lokacijaDolaska" to voznja.destinacija,
                        "vrijeme" to System.currentTimeMillis(),
                        "tip" to when {
                            voznja.hitna -> "BRZA"
                            voznja.tip == "AERODROMSKA" -> "AERODROMSKA"
                            else -> "REGULARNA"
                        },
                        "telefon" to voznja.telefon,
                        "nacinPlacanja" to nacinPlacanja,
                        "imeVozaca" to voznja.imeVozaca,        // potrebno za istoriju korisnika
                        "prezimeVozaca" to voznja.prezimeVozaca,
                        "brojVozila" to voznja.brojVozila
                    )
                ).addOnSuccessListener {
                    // Obriši vožnju
                    firestore.collection("voznje").document(docId)
                        .delete()
                        .addOnSuccessListener {
                            // Postavi taksistu kao dostupnog
                            if (trenutnaSifra.isNotEmpty()) {
                                firestore.collection("vozaci").document(trenutnaSifra)
                                    .update("dostupan", true)
                            }

                            if (voznja.tip == "AERODROMSKA" && voznja.rezervacijaId.isNotEmpty()) {
                                firestore.collection("aerodromske_rezervacije")
                                    .document(voznja.rezervacijaId)
                                    .delete()
                            }

                            onSuccess()
                        }
                        .addOnFailureListener { e ->
                            onFailure(e.message ?: "Greška pri brisanju vožnje")
                        }
                }.addOnFailureListener { e ->
                    Log.e("GRESKA", "Greška pri snimanju istorije: ${e.message}")
                    onFailure(e.message ?: "Greška pri snimanju istorije")
                }
            }
            .addOnFailureListener { e ->
                onFailure(e.message ?: "Greška pri slanju notifikacije")
            }
    }

    /**
     * Taksista odustaje od već prihvaćene vožnje. Vožnja se vraća u stanje "nije prihvaćena"
     * i briše se želja za konkretnim taksistom, pa je može preuzeti bilo ko.
     */
    fun odbijVoznju(voznja: Voznja, onSuccess: () -> Unit = {}, onFailure: (String) -> Unit = {}) {
        val docId = voznja.id ?: run {
            onFailure("ID vožnje nije pronađen")
            return
        }

        val mojaPrihvacena = voznja.prihvacena && voznja.vozacId == trenutnaSifra
        val rezervisanaZaMene = !voznja.prihvacena && voznja.zeljenTaksistaSifra == trenutnaSifra

        when {
            // Odustajem od vožnje koju sam već prihvatio
            mojaPrihvacena -> {
                firestore.collection("voznje").document(docId)
                    .update(
                        mapOf(
                            "prihvacena" to false,
                            "vozacId" to "",
                            "imeVozaca" to "",
                            "prezimeVozaca" to "",
                            "brojVozila" to "",
                            "zeljenTaksistaSifra" to "",
                            "notifikacija" to "Taksista trenutno nije dostupan. Drugi taksista će preuzeti vašu vožnju."
                        )
                    )
                    .addOnSuccessListener {
                        if (trenutnaSifra.isNotEmpty()) {
                            firestore.collection("vozaci").document(trenutnaSifra).update("dostupan", true)
                        }
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        onFailure(e.message ?: "Greška pri odbijanju vožnje")
                    }
            }

            // Odbijam vožnju koja je rezervisana za mene: odmah je oslobodi za sve
            rezervisanaZaMene -> {
                firestore.collection("voznje").document(docId)
                    .update(
                        mapOf(
                            "zeljenTaksistaSifra" to "",
                            "notifikacija" to "Taksista trenutno nije dostupan. Drugi taksista će preuzeti vašu vožnju."
                        )
                    )
                    .addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { e ->
                        onFailure(e.message ?: "Greška pri odbijanju vožnje")
                    }
            }

            // Tuđa ili slobodna vožnja: ništa se ne mijenja u bazi, samo se zatvara panel
            else -> onSuccess()
        }
    }

    /**
     * Sluša promjene u kolekciji "voznje" u realnom vremenu (snapshot listener).
     * Svaka promjena u bazi (nova, prihvaćena, otkazana vožnja) odmah osvježi listu na ekranu,
     * bez ručnog ponovnog učitavanja. Prethodni listener se prvo ukloni da se ne dupliraju.
     */
    fun listenForActiveRides() {
        listener?.remove()
        listener = firestore.collection("voznje")
            .whereEqualTo("zavrsena", false)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("TaxiViewModel", "Greška pri čitanju vožnji", e)
                    return@addSnapshotListener
                }

                // Svaki dokument se ručno pretvara u Voznja; neispravan dokument se preskače, ne ruši aplikaciju
                val lista = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        Voznja(
                            id = doc.id,
                            telefon = doc.getString("telefon") ?: "",
                            startLokacija = doc.getString("lokacijaPolaska") ?: "",
                            destinacija = doc.getString("lokacijaDolaska") ?: "",
                            udaljenostM = doc.getDouble("udaljenost") ?: 0.0,
                            cijenaKM = doc.getDouble("cijena") ?: 0.0,
                            prihvacena = doc.getBoolean("prihvacena") ?: false,
                            zavrsena = doc.getBoolean("zavrsena") ?: false,
                            otkazana = doc.getBoolean("otkazana") ?: false,
                            vrijemeDoLokacijeMin = (doc.getLong("vrijemeDoLokacijeMin") ?: 0).toInt(),
                            opis = doc.getString("opis"),
                            imeVozaca = doc.getString("imeVozaca") ?: "",
                            prezimeVozaca = doc.getString("prezimeVozaca") ?: "",
                            brojVozila = doc.getString("brojVozila") ?: "",
                            vozacId = doc.getString("vozacId") ?: "",
                            zeljenTaksistaSifra = doc.getString("zeljenTaksistaSifra") ?: "",
                            hitna = doc.getBoolean("hitna") ?: false,
                            trebaAsistenciju = doc.getBoolean("trebaAsistenciju") ?: false,
                            tip = doc.getString("tip") ?: "REGULARNA",
                            rezervacijaId = doc.getString("rezervacijaId") ?: "",
                            brojKofera = (doc.getLong("brojKofera") ?: 0).toInt(),
                            vrijeme = doc.getLong("vrijeme") ?: 0L,
                        )

                    } catch (ex: Exception) {
                        Log.e("TaxiViewModel", "Greška mapiranja dokumenta", ex)
                        null
                    }
                } ?: emptyList()

                nezavrseneVoznje = lista.filter { !it.otkazana }

                // Ako aktivna vožnja više ne postoji u bazi (npr. završena ili otkazana), ukloni je sa ekrana
                if (aktivnaVoznja != null) {
                    val postoji = nezavrseneVoznje.any { it.id == aktivnaVoznja?.id }
                    if (!postoji) aktivnaVoznja = null
                }
            }
    }

    /**
     * Brza vožnja: sistem sam bira najbližeg slobodnog taksistu.
     * 1. Isključe se taksisti koji već voze, pa se uzmu samo dostupni.
     * 2. Haversine formulom (zračna linija) suzi se izbor na 5 najbližih.
     * 3. Za tih 5 paralelno se pita OSRM za stvarno vrijeme vožnje cestom.
     * 4. Vožnja se upisuje sa "zeljenTaksistaSifra" = taksista s najkraćim vremenom.
     * Paralelni dio (korak 3) je onaj koji se mjeri u poglavlju 7.
     */
    fun brzaVoznja(
        telefon: String,
        lokacijaPolaska: String,
        putnikLat: Double,
        putnikLng: Double,
        trebaAsistenciju: Boolean = false,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {}
    ) {
        Log.d("BRZA_TEST", "brzaVoznja pozvana")
        val userId = auth.currentUser?.uid ?: run {
            Log.d("BRZA_TEST", "userId je null")
            onFailure("Korisnik nije prijavljen")
            return
        }
        Log.d("BRZA_TEST", "userId = $userId")

        // Taksisti koji trenutno voze (prihvaćene, a nezavršene vožnje) ne mogu biti kandidati
        firestore.collection("voznje")
            .whereEqualTo("prihvacena", true)
            .whereEqualTo("zavrsena", false)
            .get()
            .addOnSuccessListener { aktivneVoznje ->
                val zauzetiVozaci = aktivneVoznje.documents
                    .mapNotNull { it.getString("vozacId") }
                    .toSet()

                firestore.collection("vozaci")
                    .whereEqualTo("dostupan", true)
                    .get()
                    .addOnSuccessListener { vozaciSnapshot ->
                        Log.d("BRZA_TEST", "Upit 2 (dostupni vozaci) uspio, broj: ${vozaciSnapshot.size()}")
                        val kandidati = vozaciSnapshot.documents.filter { it.id !in zauzetiVozaci }
                        Log.d("BRZA_TEST", "Kandidati poslije filtera: ${kandidati.size}")

                        if (kandidati.isEmpty()) {
                            onFailure("Trenutno nema dostupnih taksista.")
                            return@addOnSuccessListener
                        }

                        viewModelScope.launch {
                            // KORAK 1 — Haversine: grubo suzavanje na 5 najbližih po vazdušnoj liniji
                            val saUdaljenoscu = kandidati.mapNotNull { doc ->
                                val lat = doc.getDouble("lat")
                                val lng = doc.getDouble("lng")
                                if (lat == null || lng == null) return@mapNotNull null
                                Triple(doc.id, lat, lng)
                            }
                            Log.d("BRZA_TEST", "Kandidati sa koordinatama: ${saUdaljenoscu.size}")


                            if (saUdaljenoscu.isEmpty()) {
                                onFailure("Nijedan taksista trenutno nema poznatu lokaciju.")
                                return@launch
                            }

                            val top5 = saUdaljenoscu
                                .sortedBy { (_, lat, lng) -> udaljenostKm(putnikLat, putnikLng, lat, lng) }
                                .take(5)

                            // KORAK 2 — OSRM: stvarno vrijeme vožnje, paralelno, samo za top5
                            // Jedan async po kandidatu; awaitAll čeka sve odgovore, pa je ukupno
                            // vrijeme približno trajanje najsporijeg poziva, a ne zbir svih pet.

                            val vremeStart = System.currentTimeMillis()

                            val vremenaVoznje = top5.map { (id, lat, lng) ->
                                async(Dispatchers.IO) {
                                    val zracno = udaljenostKm(putnikLat, putnikLng, lat, lng)
                                    val trajanje = pozovOsrmTrajanje(putnikLat, putnikLng, lat, lng)
                                    Log.d(
                                        "BRZA_TEST",
                                        "Vozač $id: zračno=${"%.2f".format(zracno)} km, " +
                                                "OSRM=${trajanje?.let { "%.0f s".format(it) } ?: "NEMA ODGOVORA"}"
                                    )
                                    // Ako OSRM ne odgovori, procjena = zračna udaljenost uz prosječnih 30 km/h
                                    id to (trajanje ?: (zracno / 30.0 * 3600.0))
                                }
                            }.awaitAll()

                            val vremeKraj = System.currentTimeMillis()
                            Log.d("PARALELIZAM_BRZA", "Paralelno OSRM (${top5.size} kandidata): ${vremeKraj - vremeStart}ms")

                            val najblizi = vremenaVoznje.minByOrNull { it.second }
                                ?: top5.first().first.let { it to 0.0 } // fallback ako OSRM ne odgovori nijednom

                            // Brza vožnja ima fiksnu cijenu; vožnja se odmah rezerviše za najbližeg taksistu
                            val cijena = 3.0
                            val voznja = hashMapOf(
                                "userId" to userId,
                                "telefon" to telefon,
                                "lokacijaPolaska" to lokacijaPolaska,
                                "lokacijaDolaska" to "Instant vožnja",
                                "udaljenost" to 0.0,
                                "cijena" to cijena,
                                "vrijeme" to System.currentTimeMillis(),
                                "prihvacena" to false,
                                "zavrsena" to false,
                                "otkazana" to false,
                                "notifikacija" to "",
                                "opis" to "Fiksna cijena: ${"%.2f".format(cijena)} KM",
                                "zeljenTaksistaSifra" to najblizi.first,
                                "hitna" to true,
                                "tip" to "BRZA",
                                "trebaAsistenciju" to trebaAsistenciju
                            )

                            firestore.collection("voznje")
                                .add(voznja)
                                .addOnSuccessListener { onSuccess() }
                                .addOnFailureListener { e ->
                                    onFailure(e.message ?: "Greška pri kreiranju brze vožnje")
                                }
                        }
                    }
                    .addOnFailureListener { e ->
                        onFailure(e.message ?: "Greška pri učitavanju taksista")
                    }
            }
            .addOnFailureListener { e ->
                onFailure(e.message ?: "Greška")
            }
    }

    /**
     * Pita javni OSRM server za trajanje vožnje cestom između dvije tačke.
     * Vraća sekunde, ili null ako zahtjev ne uspije (greška mreže, prekoračen rok, prazan odgovor).
     * Radi se na IO niti jer je mrežni poziv blokirajući. Rok je 5 sekundi da jedan spor
     * poziv ne zaustavi cijelu brzu vožnju.
     */
    private suspend fun pozovOsrmTrajanje(
        odLat: Double, odLng: Double,
        doLat: Double, doLng: Double
    ): Double? = withContext(Dispatchers.IO) {
        try {
            // Pažnja: OSRM traži koordinate u redoslijedu "lng,lat", a ne "lat,lng"
            val urlStr = "https://router.project-osrm.org/route/v1/driving/" +
                    "$odLng,$odLat;$doLng,$doLat?overview=false"
            val url = URL(urlStr)
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.setRequestProperty("User-Agent", "com.example.taxi/1.0")

            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null
            }

            val reader = BufferedReader(InputStreamReader(conn.inputStream))
            val response = reader.readText()
            reader.close()
            conn.disconnect()

            val json = JSONObject(response)
            val routes = json.getJSONArray("routes")
            if (routes.length() == 0) return@withContext null

            routes.getJSONObject(0).getDouble("duration") // u sekundama
        } catch (e: Exception) {
            Log.e("OSRM_BRZA", "Greška za kandidata: ${e.message}")
            null
        }
    }

    // Sekvencijalna verzija,samo za mjerenje u radu.

    suspend fun izracunajVremenaSekvencijalno(
        kandidati: List<Triple<String, Double, Double>>,
        putnikLat: Double,
        putnikLng: Double
    ): List<Pair<String, Double>> {
        val rezultat = mutableListOf<Pair<String, Double>>()
        for ((id, lat, lng) in kandidati) {
            val trajanje = pozovOsrmTrajanje(putnikLat, putnikLng, lat, lng)
            if (trajanje != null) rezultat.add(id to trajanje)
        }
        return rezultat
    }

    // Poređenje paralelno vs sekvencijalno za OSRM korak (samo za mjerenje u radu, ne koristi se u normalnom radu aplikacije)
    // Rezultati se ispisuju u Logcat pod oznakom BENCH_BRZA.
    fun benchmarkBrza(putnikLat: Double, putnikLng: Double) {
        viewModelScope.launch {
            val snapshot = firestore.collection("vozaci").get().await()
            val kandidati = snapshot.documents.mapNotNull { doc ->
                val lat = doc.getDouble("lat")
                val lng = doc.getDouble("lng")
                if (lat == null || lng == null) null else Triple(doc.id, lat, lng)
            }.take(5)

            if (kandidati.isEmpty()) {
                Log.d("BENCH_BRZA", "Nema vozača sa koordinatama")
                return@launch
            }

            // Zagrijavanje: prvi poziv je sporiji (uspostavljanje veze), pa se ne računa u mjerenje
            pozovOsrmTrajanje(putnikLat, putnikLng, kandidati[0].second, kandidati[0].third)
            val par = measureTimeMillis {
                kandidati.map { (_, lat, lng) ->
                    async(Dispatchers.IO) { pozovOsrmTrajanje(putnikLat, putnikLng, lat, lng) }
                }.awaitAll()
            }
            val seq = measureTimeMillis {
                izracunajVremenaSekvencijalno(kandidati, putnikLat, putnikLng)
            }

            Log.d("BENCH_BRZA", "N=${kandidati.size} seq=${seq}ms par=${par}ms ubrzanje=${"%.2f".format(seq.toDouble() / par)}x")
        }
    }

    // Kad se ViewModel uništi, skida se Firestore listener da ne ostane aktivan i ne troši resurse
    override fun onCleared() {
        super.onCleared()
        listener?.remove()
    }
}