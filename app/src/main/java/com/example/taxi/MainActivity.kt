package com.example.taxi

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.taxi.ui.theme.TAXITheme
import kotlinx.coroutines.launch

/**
 * Jedina aktivnost u aplikaciji. Navigacija između ekrana nije rađena
 * preko NavHost-a, nego preko promjenljive "uloga" koja određuje koji se ekran prikazuje.
 */
class MainActivity : ComponentActivity() {
    @SuppressLint("StateFlowValueCalledInComposition")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel(this)
        enableEdgeToEdge()

        setContent {
            TAXITheme {
                val taxiViewModel: TaxiViewModel = viewModel()
                val anonymousViewModel: AnonymousAuthViewModel = viewModel()

                // Trenutni ekran: null je izbor naloga, ostalo su ekrani putnika i taksiste
                var uloga by remember { mutableStateOf<String?>(null) }
                // rememberSaveable da broj telefona i šifra prežive rotaciju ekrana
                var brojTelefona by rememberSaveable { mutableStateOf("") }
                var locationPermissionGranted by remember { mutableStateOf(false) }
                var sifraValidna by rememberSaveable { mutableStateOf(false) }
                var taksistaSifra by rememberSaveable { mutableStateOf("") }
                var odabranTaksista by remember { mutableStateOf<TaksistaPodaci?>(null) }
                var odabranTaksistaAerodrom by remember { mutableStateOf<TaksistaPodaci?>(null) }
                var odabranaStavkaMeni by remember { mutableStateOf(DonjaStavka.POCETNA) }
                var prikaziAerodromskuFormu by remember { mutableStateOf(false) }
                val context = LocalContext.current
                val phoneStore = remember { PhoneStore(context) }
                val scope = rememberCoroutineScope()

                // Putniku se pri ulasku vraća posljednji uneseni broj telefona
                LaunchedEffect(uloga) {
                    if (uloga == "individual" && brojTelefona.isEmpty()) {
                        val saved = phoneStore.get()
                        android.util.Log.d("PHONE", "učitano: '$saved'")
                        if (saved.isNotEmpty()) brojTelefona = saved
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    // Dovoljno je da korisnik odobri bilo preciznu ili približnu lokaciju
                    locationPermissionGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                }

                // Pri pokretanju provjeri dozvolu za lokaciju i traži je ako je nema
                LaunchedEffect(Unit) {
                    val fineLocationGranted = ContextCompat.checkSelfPermission(
                        this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val coarseLocationGranted = ContextCompat.checkSelfPermission(
                        this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    locationPermissionGranted = fineLocationGranted || coarseLocationGranted

                    if (!locationPermissionGranted) {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        // Prikazuje ekran prema trenutnoj vrijednosti "uloga"
                        when (uloga) {
                            null -> NalogIzbor { izabrana -> uloga = izabrana }

                            "individual" -> IndividualEkran(
                                telefon = brojTelefona,
                                onTelefonPromjena = {
                                    brojTelefona = it
                                    scope.launch { phoneStore.save(it) }
                                },
                                onVratiSe = { uloga = null },
                                onLokacija = { uloga = "lokacija" },
                                viewModel = anonymousViewModel
                            )

                            "corporate" -> {
                                var greskaSifra by remember { mutableStateOf<String?>(null) }

                                // Taksista vidi svoj ekran tek kad se šifra provjeri u bazi
                                if (sifraValidna) {
                                    CorporateEkran(
                                        taxiViewModel = taxiViewModel,
                                        korisnikovTelefon = brojTelefona,
                                        vozacSifra = taksistaSifra,
                                        onVratiSe = {
                                            uloga = null
                                            sifraValidna = false
                                            taksistaSifra = ""
                                        },
                                        onVoznjaZavrsena = { voznja -> },
                                        onRecenzije = { uloga = "recenzija" },
                                        onFinansije = { uloga = "finansije" }
                                    )

                                } else {
                                    // Ekran za unos šifre taksiste
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Graphite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(24.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(150.dp)
                                                        .background(
                                                            Brush.radialGradient(
                                                                colors = listOf(AccentPeach.copy(alpha = 0.25f), Color.Transparent)
                                                            )
                                                        )
                                                )
                                                AppBedz()
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            Text(
                                                text = "Taksista prijava",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = AccentPeach
                                            )
                                            Text(
                                                text = "Unesite šifru za pristup nalogu",
                                                fontSize = 13.sp,
                                                color = LightGray,
                                                modifier = Modifier.padding(top = 6.dp, bottom = 32.dp)
                                            )

                                            // Kartica sa poljem za šifru
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.85f)
                                                    .shadow(6.dp, RoundedCornerShape(16.dp))
                                                    .background(GraphiteVariant, RoundedCornerShape(16.dp))
                                                    .border(1.dp, BorderMuted, RoundedCornerShape(16.dp))
                                                    .padding(20.dp)
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    OutlinedTextField(
                                                        value = taksistaSifra,
                                                        onValueChange = { taksistaSifra = it },
                                                        label = { Text("Šifra", color = AccentPeach) },
                                                        singleLine = true,
                                                        visualTransformation = PasswordVisualTransformation(),
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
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

                                                    greskaSifra?.let {
                                                        Spacer(modifier = Modifier.height(12.dp))
                                                        Text(it, color = ErrorRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                    }

                                                    Spacer(modifier = Modifier.height(20.dp))

                                                    Button(
                                                        onClick = {
                                                            if (taksistaSifra.isBlank()) {
                                                                greskaSifra = "Unesite šifru."
                                                                return@Button
                                                            }
                                                            greskaSifra = null

                                                            // Šifra se provjerava u Firestore-u, a pri grešci se polje briše
                                                            anonymousViewModel.provjeriSifruVozaca(
                                                                sifra = taksistaSifra,
                                                                onSuccess = { ime, prezime, registracija ->
                                                                    sifraValidna = true
                                                                    greskaSifra = null
                                                                },
                                                                onFailure = { poruka ->
                                                                    greskaSifra = poruka
                                                                    taksistaSifra = ""
                                                                }
                                                            )
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = AccentPeach),
                                                        shape = RoundedCornerShape(14.dp),
                                                        modifier = Modifier.fillMaxWidth().height(50.dp)
                                                    ) {
                                                        Text("Potvrdi", color = Graphite, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(20.dp))

                                            TextButton(
                                                onClick = {
                                                    uloga = null
                                                    taksistaSifra = ""
                                                    greskaSifra = null
                                                }
                                            ) {
                                                Text("Nazad", color = LightGray, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            "lokacija" -> {
                                // Bez dozvole za lokaciju ekran sa mapom nema smisla
                                if (locationPermissionGranted) {
                                    LokacijaEkran(
                                        viewModel = taxiViewModel,
                                        telefon = brojTelefona,
                                        onVratiSe = { uloga = "individual" },
                                        onOdaberiTaksistu = { uloga = "taksisti" },
                                        odabranTaksista = odabranTaksista,
                                        onPonistitOdabir = { odabranTaksista = null },
                                        onIstorijaVoznji = { uloga = "istorija" },
                                        // Stanje menija i forme je ovdje da se ne izgubi kad se
                                        // pređe na izbor taksiste i vrati nazad
                                        odabranaStavka = odabranaStavkaMeni,
                                        onOdabranaStavkaPromjena = { odabranaStavkaMeni = it },
                                        prikaziAerodromskuFormu = prikaziAerodromskuFormu,
                                        onPrikaziAerodromskuFormuPromjena = { prikaziAerodromskuFormu = it },
                                        odabranTaksistaAerodrom = odabranTaksistaAerodrom,
                                        onOdaberiTaksistuAerodrom = { uloga = "taksisti_aerodrom" },
                                        onPonistitOdabirAerodrom = { odabranTaksistaAerodrom = null }
                                    )
                                } else {
                                    Text(
                                        text = "Aplikacija nema dozvolu za pristup lokaciji.",
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
                                    )
                                }
                            }

                            "recenzija" -> {
                                RecenzijeEkran(
                                    vozacId = taksistaSifra,
                                    onVratiSe = { uloga = "corporate" }
                                )
                            }

                            "taksisti" -> {
                                TaksistiEkran(
                                    onTaksistaOdabran = { taksista ->
                                        odabranTaksista = taksista
                                        uloga = "lokacija"
                                    },
                                    onVratiSe = { uloga = "lokacija" }
                                )
                            }

                            "finansije" -> {
                                FinansijskiEkran(
                                    vozacSifra = taksistaSifra,
                                    dnevnaZarada = taxiViewModel.dnevnaZarada,
                                    onVratiSe = { uloga = "corporate" }
                                )
                            }

                            "istorija" -> {
                                IstorijaVoznjiEkran(
                                    telefon = brojTelefona,
                                    onVratiSe = { uloga = "lokacija" }
                                )
                            }

                            // Isti ekran kao "taksisti", ali se odabir čuva za aerodromsku rezervaciju
                            "taksisti_aerodrom" -> {
                                TaksistiEkran(
                                    onTaksistaOdabran = { taksista ->
                                        odabranTaksistaAerodrom = taksista
                                        uloga = "lokacija"
                                    },
                                    onVratiSe = { uloga = "lokacija" }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Od Androida 8 notifikacije moraju imati kanal, pa se kreira pri pokretanju aplikacije
fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channelId = "taxi_channel"
        val name = "Taxi Notifikacije"
        val descriptionText = "Obavijesti o dolasku taksija"
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(channelId, name, importance).apply {
            description = descriptionText
        }
        val notificationManager: NotificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}