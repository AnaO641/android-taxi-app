package com.example.taxi

import AerodromskaRezervacija
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.clickable
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Forma (bottom sheet) za rezervaciju aerodromskog prevoza.
 *
 * Korisnik unosi broj leta, destinaciju, broj kofera i vrijeme slijetanja, a po želji
 * bira taksistu. Rezervacija se upisuje u Firestore sa statusom "cekanje", a kasnije je
 * aktivira AerodromskaProvjeraWorker kad se približi vrijeme slijetanja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AerodromskaRezervacijaForm(
    telefon: String,
    odabranTaksista: TaksistaPodaci?,
    onOdaberiTaksistu: () -> Unit,
    onPonistitOdabirTaksiste: () -> Unit,
    onZatvori: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val firestore = FirebaseFirestore.getInstance()

    // Uneseni podaci žive u ViewModel-u vezanom za Activity, a ne u samoj formi. Zato se
    // ne gube kad se forma zatvori (npr. korisnik ode da izabere taksistu) ili se ekran rotira.
    val nacrt: NacrtViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
    var brojLeta by nacrt::brojLeta
    var destinacija by nacrt::aerodromDestinacija
    var odabraniMillis by nacrt::vrijemeSlijetanja
    var brojKofera by nacrt::brojKofera

    // Stanje koje je bitno samo dok je forma otvorena
    var greska by remember { mutableStateOf<String?>(null) }
    var cuvanje by remember { mutableStateOf(false) }

    val formatter = remember { SimpleDateFormat("dd.MM.yyyy. HH:mm", Locale.getDefault()) }

    // Prvo se bira datum, pa u povratnom pozivu vrijeme; rezultat se čuva kao milisekunde.
    fun otvoriDatumVrijemeBirac() {
        val kalendar = Calendar.getInstance()
        DatePickerDialog(
            context,
            { _, godina, mjesec, dan ->
                TimePickerDialog(
                    context,
                    { _, sat, minuta ->
                        kalendar.set(godina, mjesec, dan, sat, minuta, 0)
                        odabraniMillis = kalendar.timeInMillis
                    },
                    kalendar.get(Calendar.HOUR_OF_DAY),
                    kalendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            kalendar.get(Calendar.YEAR),
            kalendar.get(Calendar.MONTH),
            kalendar.get(Calendar.DAY_OF_MONTH)
        ).apply {
            // Ne dozvoljava izbor datuma u prošlosti
            datePicker.minDate = System.currentTimeMillis()
        }.show()
    }

    ModalBottomSheet(
        onDismissRequest = onZatvori,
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
            Text("Rezerviši prevoz sa aerodroma", color = AccentPeach, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Vozač će vas pokupiti nakon slijetanja.", color = LightGray, fontSize = 13.sp)

            OutlinedTextField(
                value = brojLeta,
                // Broj leta se uvijek pretvara u velika slova (npr. "os342" -> "OS342")
                onValueChange = { brojLeta = it.uppercase() },
                label = { Text("Broj leta", color = AccentPeach) },
                placeholder = { Text("npr. OS342", color = BorderMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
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

            OutlinedTextField(
                value = destinacija,
                onValueChange = { destinacija = it },
                label = { Text("Destinacija", color = AccentPeach) },
                placeholder = { Text("Adresa ili mjesto", color = BorderMuted) },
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Graphite, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Broj kofera", color = LightGray, fontSize = 14.sp)
                    Text("Svaki kofer se dodatno naplaćuje", color = BorderMuted, fontSize = 11.sp)
                }
                // broj kofera je ograničen na 0-5; cijena se kasnije dodatno računa po koferu
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        "−",
                        color = AccentPeach,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { if (brojKofera > 0) brojKofera-- }
                    )
                    Text("$brojKofera", color = LightGray, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "+",
                        color = AccentPeach,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { if (brojKofera < 5) brojKofera++ }
                    )
                }
            }

            // Dugme za izbor datuma/vremena
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Graphite, RoundedCornerShape(12.dp))
                    .clickable { otvoriDatumVrijemeBirac() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Vrijeme slijetanja", color = LightGray, fontSize = 14.sp)
                Text(
                    odabraniMillis?.let { formatter.format(Date(it)) } ?: "Izaberi",
                    color = if (odabraniMillis != null) AccentPeach else BorderMuted,
                    fontWeight = FontWeight.Medium
                )
            }

            greska?.let {
                Text(it, color = ErrorRed, fontSize = 13.sp)
            }
            // Izbor taksiste je opcion, ekran za izbor otvara roditelj preko onOdaberiTaksistu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Graphite, RoundedCornerShape(12.dp))
                    .clickable { onOdaberiTaksistu() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Željeni taksista (opciono)", color = LightGray, fontSize = 14.sp)
                Text(
                    odabranTaksista?.let { "${it.ime} ${it.prezime}" } ?: "",
                    color = if (odabranTaksista != null) AccentPeach else BorderMuted,
                    fontWeight = FontWeight.Medium
                )
            }

            if (odabranTaksista != null) {
                TextButton(onClick = onPonistitOdabirTaksiste) {
                    Text("Poništi izbor", color = ErrorRed, fontSize = 12.sp)
                }
            }

            Button(
                onClick = {
                    // Provjera obaveznih polja, prikazuje se prva greška na koju se naiđe
                    when {
                        brojLeta.isBlank() -> greska = "Unesite broj leta."
                        destinacija.isBlank() -> greska = "Unesite destinaciju."
                        odabraniMillis == null -> greska = "Izaberite vrijeme slijetanja."
                        else -> {
                            greska = null
                            cuvanje = true
                            // status = "cekanje" je ono što kasnije traži worker kad bira
                            // rezervacije za aktivaciju. Prazna šifra znači da taksista nije izabran.
                            val rezervacija = AerodromskaRezervacija(
                                telefon = telefon,
                                brojLeta = brojLeta,
                                destinacija = destinacija,
                                vrijemeSlijetanja = odabraniMillis!!, // sigurno nije null, provjereno iznad
                                status = "cekanje",
                                zeljenTaksistaSifra = odabranTaksista?.sifra ?: "",
                                brojKofera = brojKofera
                            )
                            firestore.collection("aerodromske_rezervacije")
                                .add(rezervacija)
                                .addOnSuccessListener {
                                    cuvanje = false
                                    // Nakon uspješnog upisa briše se sačuvani nacrt da forma sljedeći put bude prazna
                                    nacrt.ocistiAerodrom()
                                    onZatvori()
                                }
                                .addOnFailureListener {
                                    cuvanje = false
                                    greska = "Greška prilikom čuvanja: ${it.localizedMessage}"
                                }
                        }
                    }
                },
                // Dok traje upis dugme je onemogućeno, da se rezervacija ne pošalje dvaput
                enabled = !cuvanje,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentPeach,
                    disabledContainerColor = BorderMuted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (cuvanje) {
                    CircularProgressIndicator(color = Graphite, modifier = Modifier.size(20.dp))
                } else {
                    Text("Sačuvaj rezervaciju", color = Graphite, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}