package com.example.taxi

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Prijava u aplikaciju. Putnik se prijavljuje anonimno (Firebase Authentication),
 * a taksista unosi šifru koja se provjerava u bazi.
 */
class AnonymousAuthViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    // Poruka o stanju prijave, korisna za praćenje i ispis
    private val _loginState = MutableStateFlow<String?>(null)
    val loginState: StateFlow<String?> = _loginState

    // Šifra taksiste koji je trenutno prijavljen
    var trenutnaSifra by mutableStateOf("")
        private set

    init {
        // Ako je korisnik već prijavljen (npr. od ranije), to se samo zabilježi
        auth.currentUser?.let {
            _loginState.value = "Logged in"
        }
    }

    /**
     * Anonimna prijava sa ulogom. Ako je korisnik već prijavljen, ne prijavljuje
     * se ponovo, nego se samo osvježe podaci u kolekciji "users".
     * @param value pomoćno polje, za putnika se trenutno šalje prazno
     * @param role "individual" ili "taxi_driver"
     */
    fun signInAnonymously(
        value: String,
        role: String,
        onSuccess: () -> Unit = {},
        onFailure: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val currentUser = auth.currentUser
            if (currentUser != null) {
                saveUserData(value, role)
                _loginState.value = "User already logged in: ${currentUser.uid}"
                onSuccess()
            } else {
                auth.signInAnonymously()
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            _loginState.value = "User logged in: ${task.result?.user?.uid}"
                            saveUserData(value, role)
                            onSuccess()
                        } else {
                            val msg = task.exception?.message ?: "Login failed"
                            _loginState.value = msg
                            onFailure(msg)
                        }
                    }
            }
        }
    }

    /**
     * Upisuje ulogu korisnika u kolekciju "users", a dokument se zove po uid-u
     * koji je Firebase dodijelio pri anonimnoj prijavi.
     */
    private fun saveUserData(value: String, role: String) {
        val uid = auth.currentUser?.uid ?: return
        val data = hashMapOf(
            "value" to value,
            "role" to role
        )
        db.collection("users").document(uid)
            .set(data)
            .addOnSuccessListener { Log.d("Firestore", "Saved $role for $uid") }
            .addOnFailureListener { e -> Log.e("Firestore", "Error saving user data", e) }
    }

    // Upisuje običnu vožnju u bazu sa početnim stanjem (nije prihvaćena ni završena)
    fun pozoviTaxi(
        telefon: String,
        lokacijaPolaska: String,
        lokacijaDolaska: String,
        cijena: Double,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val userId = auth.currentUser?.uid ?: run {
            onFailure("Korisnik nije prijavljen")
            return
        }

        val voznja = hashMapOf(
            "userId" to userId,
            "telefon" to telefon,
            "lokacijaPolaska" to lokacijaPolaska,
            "lokacijaDolaska" to lokacijaDolaska,
            "udaljenost" to 0.0,
            "cijena" to cijena,
            "prihvacena" to false,
            "zavrsena" to false,
            "vrijemeDoLokacijeMin" to 0
        )

        db.collection("voznje")
            .add(voznja)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e -> onFailure(e.message ?: "Greška pri dodavanju vožnje") }
    }

    /**
     * Provjera šifre taksiste u dva koraka: šifra se prvo traži u kolekciji
     * "taksisti_sifre" (unaprijed upisani podaci vozača), a ako postoji, otvara se
     * dokument vozača u kolekciji "vozaci" koji se zove po šifri. Dnevna zarada se
     * zadržava, a ako dokument ne postoji, kreira se sa zaradom 0.
     */
    fun provjeriSifruVozaca(
        sifra: String,
        onSuccess: (String, String, String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        db.collection("taksisti_sifre")
            .whereEqualTo("sifra", sifra)
            .get()
            .addOnSuccessListener { documents ->
                if (documents.isEmpty) {
                    onFailure("Pogrešna šifra. Pokušajte ponovo.")
                } else {
                    val doc = documents.first()
                    val ime = doc.getString("ime") ?: ""
                    val prezime = doc.getString("prezime") ?: ""
                    val brojVozila = doc.getString("brojVozila") ?: ""

                    trenutnaSifra = sifra

                    // Šifra je ID dokumenta vozača (umjesto uid-a)
                    db.collection("vozaci").document(sifra)
                        .get()
                        .addOnSuccessListener { vozacDoc ->
                            val zarada = vozacDoc.getDouble("dnevnaZarada") ?: 0.0
                            val datum = vozacDoc.getString("zadnjiDatumReset") ?: ""

                            db.collection("vozaci").document(sifra)
                                .set(mapOf(
                                    "ime" to ime,
                                    "prezime" to prezime,
                                    "brojVozila" to brojVozila,
                                    "dnevnaZarada" to zarada,
                                    "zadnjiDatumReset" to datum
                                ))
                            onSuccess(ime, prezime, brojVozila)
                        }
                        .addOnFailureListener {
                            // Dokument vozača se ne može pročitati, pa se kreira sa nultom zaradom
                            db.collection("vozaci").document(sifra)
                                .set(mapOf(
                                    "ime" to ime,
                                    "prezime" to prezime,
                                    "brojVozila" to brojVozila,
                                    "dnevnaZarada" to 0.0,
                                    "zadnjiDatumReset" to ""
                                ))
                            onSuccess(ime, prezime, brojVozila)
                        }
                }
            }
            .addOnFailureListener { e ->
                onFailure(e.message ?: "Greška pri provjeri šifre")
            }
    }
}