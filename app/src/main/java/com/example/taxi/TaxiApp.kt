package com.example.taxi

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import org.osmdroid.config.Configuration
import java.util.concurrent.TimeUnit
import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder

/**
 * Klasa Application: izvršava se jednom pri pokretanju procesa aplikacije, prije bilo kog ekrana.
 * Ovdje se radi ono što treba biti podešeno globalno: konfiguracija mape i zakazivanje
 * pozadinske provjere aerodromskih rezervacija.
 * Mora biti navedena u AndroidManifest.xml (android:name=".TaxiApp") da bi je sistem koristio.
 */
class TaxiApp : Application() {
    override fun onCreate() {
        super.onCreate()

        // Podešavanje OSMDroid mape: gdje se čuvaju keširane pločice mape
        Configuration.getInstance().load(
            this,
            getSharedPreferences("osmdroid", MODE_PRIVATE)
        )
        // OpenStreetMap serveri traže da se aplikacija identifikuje; bez User-Agent-a
        // mogu odbiti zahtjeve za pločice mape
        Configuration.getInstance().userAgentValue = "TaksIS-App/1.0 (kontakt@taksis.ba)"

        pokreniPeriodicnuProvjeru()
    }

    /**
     * Zakazuje AerodromskaProvjeraWorker da se izvršava svakih 15 minuta, i kad je aplikacija zatvorena.
     * 15 minuta je najkraći interval koji WorkManager dozvoljava za periodične zadatke.
     */
    private fun pokreniPeriodicnuProvjeru() {
        val periodicniZahtjev = PeriodicWorkRequestBuilder<AerodromskaProvjeraWorker>(
            15, TimeUnit.MINUTES
        ).build()

        // Unique + keep: zadatak se zakazuje samo jednom. Pri svakom sljedećem pokretanju
        // aplikacije postojeći ostaje na snazi umjesto da se napravi još jedan (duplirane provjere).
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "provjera_aerodromskih_rezervacija",
            ExistingPeriodicWorkPolicy.KEEP,
            periodicniZahtjev
        )
    }

    // Pomoćno za testiranje: pokreće provjeru odmah, bez čekanja do 15 minuta
    object AerodromskiTest {
        fun pokreniOdmah(context: Context) {
            val zahtjev = OneTimeWorkRequestBuilder<AerodromskaProvjeraWorker>().build()
            WorkManager.getInstance(context).enqueue(zahtjev)
        }
    }
}