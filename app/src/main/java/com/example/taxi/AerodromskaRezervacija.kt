/**
 * Aerodromska rezervacija onako kako je čuvana u Firestore kolekciji "aerodromske_rezervacije".
 * Pravi je korisnik u formi za rezervaciju, a kasnije je aktivira AerodromskaProvjeraWorker.
 *
 * Sva polja imaju početne vrijednosti jer Firestore pri čitanju (toObject) mora moći
 * da napravi objekat bez argumenata, a zatim popuni polja iz dokumenta.
 */
data class AerodromskaRezervacija(
    val telefon: String = "",             // Telefon korisnika koji je napravio rezervaciju (po njemu se rezervacije filtriraju)
    val brojLeta: String = "",            // npr. "OS342"
    val destinacija: String = "",         // Kuda putnik ide nakon slijetanja
    val vrijemeSlijetanja: Long = 0L,     // Vrijeme slijetanja u milisekundama; worker po njemu bira šta aktivirati
    val status: String = "cekanje",       // "cekanje" dok je ne aktivira worker, zatim "aktivirana"
    val zeljenTaksistaSifra: String = "", //otvoreno svim taksistama
    // Podaci o taksisti; prazni dok neki taksista ne prihvati vožnju
    val imeVozaca: String = "",
    val prezimeVozaca: String = "",
    val brojVozila: String = "",
    val cijena: Double = 0.0,             // Cijena koju prikazujemo korisniku kad taksista preuzme vožnju
    val brojKofera: Int = 0               // Utiče na cijenu (doplata po koferu)
)