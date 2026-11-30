package com.example.taxi

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// DataStore je Androidov način za trajno čuvanje malih podataka (zamjena za SharedPreferences).
// Delegat preferencesDataStore pravi samo jednu instancu po aplikaciji; podaci se čuvaju
// u datoteci "settings".
private val Context.dataStore by preferencesDataStore("settings")

/**
 * Pamti korisnikov broj telefona na uređaju da ga ne mora unositi pri svakom pokretanju aplikacije.
 */
class PhoneStore(private val context: Context) {
    private val KEY = stringPreferencesKey("telefon")

    // Vraća sačuvani telefon, ili prazan string ako ništa nije sačuvano.
    // DataStore podatke daje kao Flow, a first() uzima trenutnu vrijednost i prestaje da prati promjene.
    // Funkcija je suspend jer čitanje ide asinhrono i mora se pozvati iz korutine.
    suspend fun get(): String = context.dataStore.data.map { it[KEY] ?: "" }.first()

    // Upis je takođe asinhron i siguran za istovremene pozive (edit se izvršava kao transakcija)
    suspend fun save(telefon: String) {
        context.dataStore.edit { it[KEY] = telefon }
    }
}