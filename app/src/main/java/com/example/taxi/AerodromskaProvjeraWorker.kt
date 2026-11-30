package com.example.taxi

import AerodromskaRezervacija
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

const val DOPLATA_PO_KOFERU = 3.0

/**
 * Pozadinski zadatak (WorkManager) koji aktivira aerodromske rezervacije.
 *
 * Pronađe rezervacije koje još čekaju, a slijetanje im je u naredna 2 sata,
 * izračuna cijenu i za svaku napravi običnu vožnju u kolekciji "voznje",
 * koju onda taksisti vide i mogu prihvatiti.
 *
 * Rezervacije se obrađuju paralelno (jedna korutina po rezervaciji), a
 * dupla aktivacija je spriječena Firestore transakcijom.
 */
class AerodromskaProvjeraWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    private val cijenaService = CijenaService(applicationContext)
    companion object {
        private const val AERODROM_LAT = 43.8247
        private const val AERODROM_LNG = 18.3315
    }

    // coroutineScope: doWork ne vraća rezultat dok sve korutine unutra ne završe.
    // Ako jedna padne, ostale se otkazuju i izuzetak ide u catch ispod.
    override suspend fun doWork(): Result = coroutineScope {
        android.util.Log.d("AerodromskaProvjera", "doWork pokrenut")
        try {
            val firestore = FirebaseFirestore.getInstance()
            val sada = System.currentTimeMillis()
            val dvaSataOdSada = sada + (2 * 60 * 60 * 1000)

            // Nađi sve rezervacije koje čekaju i čije je vrijeme slijetanja blizu
            val snapshot = firestore.collection("aerodromske_rezervacije")

                .whereEqualTo("status", "cekanje")
                .whereLessThan("vrijemeSlijetanja", dvaSataOdSada)
                .get()
                .await()
            android.util.Log.d("AerodromskaProvjera", "Pronadjeno rezervacija: ${snapshot.documents.size}")

            // Aktiviraj sve pronađene rezervacije paralelno.
            // Ukupno vrijeme je približno vrijeme najsporije rezervacije, a ne zbir svih.
            val poslovi = snapshot.documents.map { doc ->
                async {
                    val rezervacija = doc.toObject(AerodromskaRezervacija::class.java)
                    if (rezervacija != null) {
                        aktivirajRezervaciju(doc.id, rezervacija, firestore)
                    }
                }
            }
            poslovi.awaitAll()

            Result.success()
        } catch (e: Exception) {
            android.util.Log.e("AerodromskaProvjera", "Greška u workeru", e)
            // retry: WorkManager će zadatak ponoviti kasnije. Ponavljanje je sigurno
            // jer je aktivacija zaštićena transakcijom (vidi ispod).
            Result.retry()
        }
    }

    private suspend fun aktivirajRezervaciju(
        docId: String,
        rezervacija: AerodromskaRezervacija,
        firestore: FirebaseFirestore
    ) {
        // Mjerenje vremena za eksperiment u radu ne utiče na logiku
        val vremeStart = System.currentTimeMillis()

        // Cijena se računa PRIJE transakcije jer uključuje mrežne pozive (geokodiranje i OSRM),
        // a Firestore transakcija ne smije raditi spore pozive i može se ponoviti.
        // Broj istovremenih prorač. ograničava semafor u CijenaService.izracunaj (max 5).
        val cijena = cijenaService.izracunaj(rezervacija.destinacija, rezervacija.brojKofera)
        val opis = "Let ${rezervacija.brojLeta}"

        val vremeKraj = System.currentTimeMillis()
        android.util.Log.d("PARALELIZAM", "Aktivacija $docId trajala: ${vremeKraj - vremeStart}ms")

        val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""

        // Vožnja koja se upisuje: prihvacena = false znači da je još nijedan taksista nije preuzeo.
        // tip = "AERODROMSKA" služi da se u aplikaciji prikaže posebna poruka umjesto "stiže za X min".
        // rezervacijaId veže vožnju za originalnu rezervaciju.
        val voznja = hashMapOf(
            "userId" to userId,
            "telefon" to rezervacija.telefon,
            "lokacijaPolaska" to "Aerodrom",
            "lokacijaDolaska" to rezervacija.destinacija,
            "udaljenost" to 0.0,
            "cijena" to cijena,
            "vrijeme" to System.currentTimeMillis(),
            "prihvacena" to false,
            "zavrsena" to false,
            "otkazana" to false,
            "notifikacija" to "",
            "opis" to opis,
            "zeljenTaksistaSifra" to rezervacija.zeljenTaksistaSifra,
            "trebaAsistenciju" to false,
            "hitna" to false,
            "tip" to "AERODROMSKA",
            "rezervacijaId" to docId,
            "brojKofera" to rezervacija.brojKofera,
        )

        val rezervacijaRef = firestore.collection("aerodromske_rezervacije").document(docId)
        val voznjaRef = firestore.collection("voznje").document() // novi ID, još ništa nije upisano

        // provjera i upis u jednoj transakciji (sve ili ništa).
        // Ako dva izvršenja zadatka istovremeno obrađuju istu rezervaciju, samo prvo vidi
        // status "cekanje" i napravi vožnju; drugo vidi "aktivirana" i ne radi ništa.
        // Tako ne nastaju duple vožnje (tkz. race condition). Firestore sam ponavlja
        // transakciju ako se dokument promijeni dok ona traje.
        val aktivirana = firestore.runTransaction { t ->
            val snap = t.get(rezervacijaRef)
            if (snap.getString("status") != "cekanje") {
                return@runTransaction false
            }
            t.set(voznjaRef, voznja)
            t.update(rezervacijaRef, "status", "aktivirana")
            true
        }.await()

        android.util.Log.d(
            "TRANSAKCIJA_AERO",
            if (aktivirana) "Aktivirana rezervacija $docId"
            else "Preskočeno: rezervacija $docId je već aktivirana"
        )
    }

}