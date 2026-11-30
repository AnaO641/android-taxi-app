package com.example.taxi

import android.Manifest
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.TextUnit
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.style.TextOverflow
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
/**
 * Glavni ekran putnika: mapa, unos destinacije, naručivanje vožnje,
 * brza vožnja, SOS, kartica i asistencija. Stanje menija i aerodromske
 * forme dolazi iz MainActivity, da se ne izgubi pri promjeni ekrana.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LokacijaEkran(
    viewModel: TaxiViewModel = viewModel(),
    telefon: String,
    onVratiSe: () -> Unit,
    onOdaberiTaksistu: () -> Unit = {},
    odabranTaksista: TaksistaPodaci? = null,
    onPonistitOdabir: () -> Unit = {},
    onIstorijaVoznji: () -> Unit = {},
    // Stanje koje se čuva u MainActivity
    odabranaStavka: DonjaStavka,
    onOdabranaStavkaPromjena: (DonjaStavka) -> Unit,
    prikaziAerodromskuFormu: Boolean,
    onPrikaziAerodromskuFormuPromjena: (Boolean) -> Unit,
    odabranTaksistaAerodrom: TaksistaPodaci?,
    onOdaberiTaksistuAerodrom: () -> Unit,
    onPonistitOdabirAerodrom: () -> Unit,
)  {
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var trenutnaLokacija by remember { mutableStateOf<GeoPoint?>(null) }
    // ViewModel vezan za aktivnost, da nedovršen unos ostane sačuvan pri promjeni ekrana
    val nacrt: NacrtViewModel = viewModel(viewModelStoreOwner = context as ComponentActivity)
    var destinacijaInput by nacrt::destinacija
    var opisInput by nacrt::opis
    var destinacijaLokacija by remember { mutableStateOf<GeoPoint?>(null) }

    val mapView = remember { MapView(context) }
    // Uzima trenutnu lokaciju i pomjera mapu i marker na nju
    fun dohvatiLokaciju() {
        val imaDozvolu =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!imaDozvolu) return

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location: Location? ->
                location?.let {
                    trenutnaLokacija = GeoPoint(it.latitude, it.longitude)
                    mapView.controller.setZoom(15.0)
                    mapView.controller.setCenter(trenutnaLokacija)
                    mapView.overlays.clear()
                    val marker = Marker(mapView).apply {
                        position = trenutnaLokacija!!
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Trenutna lokacija"
                        icon = napraviPin(context, OrangeAccent)
                    }
                    mapView.overlays.add(marker)
                    mapView.invalidate()
                }
            }
    }

    val lokacijaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { rezultat ->
        if (rezultat.resultCode == Activity.RESULT_OK) dohvatiLokaciju()
    }
    // Provjerava da li je GPS uključen, a ako nije, traži od korisnika da ga uključi
    fun provjeriIUkljuciLokaciju() {
        val zahtjev = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000L).build()
        val postavke = LocationSettingsRequest.Builder()
            .addLocationRequest(zahtjev)
            .setAlwaysShow(true)
            .build()

        LocationServices.getSettingsClient(context)
            .checkLocationSettings(postavke)
            .addOnSuccessListener { dohvatiLokaciju() }
            .addOnFailureListener { e ->
                if (e is ResolvableApiException) {
                    lokacijaLauncher.launch(IntentSenderRequest.Builder(e.resolution).build())
                }
            }
    }

    var prikaziDialog by remember { mutableStateOf(false) }
    var udaljenostKm by remember { mutableStateOf(0.0) }
    var cijenaKM by remember { mutableStateOf(0.0) }
    var porukaGreske by remember { mutableStateOf<String?>(null) }
    var uspjesnoNaruceno by remember { mutableStateOf<String?>(null) }
    var sveRute by remember { mutableStateOf<List<List<GeoPoint>>>(emptyList()) }
    var odabranaRutaIndex by remember { mutableStateOf(0) }

    var prikaziVozacDialog by remember { mutableStateOf(false) }
    var imeVozacaState by remember { mutableStateOf("") }
    var prezimeVozacaState by remember { mutableStateOf("") }
    var brojVozilaState by remember { mutableStateOf("") }
    var minuteState by remember { mutableStateOf(0) }
    // Sprječava da se dijalog sa podacima vozača prikaže više puta za istu vožnju
    var vozacDialogVecPrikazan by remember { mutableStateOf(false) }

    var prikaziRecenzijuDialog by remember { mutableStateOf(false) }
    var ocjena by remember { mutableStateOf(0) }
    var komentarInput by remember { mutableStateOf("") }
    var trenutniVozacId by remember { mutableStateOf("") }

    var prikaziBrzaVoznjaDialog by remember { mutableStateOf(false) }

    // stanja za sos
    var prikaziSOSDialog by remember { mutableStateOf(false) }
    var sosKontakt by remember { mutableStateOf("") }
    //kartica korisnika
    var prikaziKarticaDrawer by remember { mutableStateOf(false) }
    var savedBrojKartice by remember { mutableStateOf("") }
    var savedImeVlasnika by remember { mutableStateOf("") }
    var savedVrijediDo by remember { mutableStateOf("") }
    var savedBrend by remember { mutableStateOf("") }
    var karticaSacuvana by remember { mutableStateOf(false) }
    //da se slucajno ne klikne dugme za asistenciju
    var prikaziAsistencijaDialog by remember { mutableStateOf(false) }
    // stavke za meni
    var prikaziMeniSheet by remember {mutableStateOf(false)}
    var tipVoznjeState by remember { mutableStateOf("") }


    val anonymousViewModel: AnonymousAuthViewModel = viewModel()
    val firestore = FirebaseFirestore.getInstance()
    val scrollState = rememberScrollState()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    //dugme za asistenciju
    var trebaAsistenciju by remember { mutableStateOf(false) }

// Učitaj iz prefs
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        trebaAsistenciju = prefs.getBoolean("treba_asistenciju", false)
    }

    // Učitaj sačuvani SOS kontakt
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
        sosKontakt = prefs.getString("sos_kontakt", "") ?: ""
    }

    // Osluškuje vožnje ovog putnika. Kad taksista prihvati ili završi vožnju,
// u polje "notifikacija" upiše tekst. Putnik ga pročita i polje se odmah
// očisti, da se ista obavijest ne prikaže dvaput.

    LaunchedEffect(Unit) {
        firestore.collection("voznje")
            .whereEqualTo("telefon", telefon)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                snapshot?.documents?.forEach { doc ->
                    val notifikacija = doc.getString("notifikacija")
                    if (!notifikacija.isNullOrEmpty()) {
                        doc.reference.update("notifikacija", "")

                        val prihvacena = doc.getBoolean("prihvacena") ?: false
                        // Završena vožnja otvara recenziju, prihvaćena podatke o vozaču, a ostalo je obična poruka

                        when {
                            notifikacija.contains("završen") ||
                                    notifikacija.contains("zavrsena") ||
                                    notifikacija.contains("završena") -> {
                                prikaziRecenzijuDialog = true
                            }
                            prihvacena && !vozacDialogVecPrikazan -> {
                                imeVozacaState = doc.getString("imeVozaca") ?: ""
                                prezimeVozacaState = doc.getString("prezimeVozaca") ?: ""
                                brojVozilaState = doc.getString("brojVozila") ?: ""
                                minuteState = (doc.getLong("vrijemeDoLokacijeMin") ?: 0).toInt()
                                tipVoznjeState = doc.getString("tip") ?: ""
                                trenutniVozacId = doc.getString("vozacId") ?: ""
                                prikaziVozacDialog = true
                                vozacDialogVecPrikazan = true
                            }
                            else -> {
                                uspjesnoNaruceno = notifikacija
                            }
                        }
                    }
                }
            }
    }
    // Učitava sačuvanu karticu putnika (samo zadnje 4 cifre, ime, datum i brend)
    LaunchedEffect(telefon) {
        firestore.collection("korisnici").document(telefon)
            .get()
            .addOnSuccessListener { doc ->
                if (doc.getBoolean("karticaSacuvana") == true) {
                    karticaSacuvana = true
                    savedBrojKartice = doc.getString("karticaPoslednje4") ?: ""
                    savedImeVlasnika = doc.getString("karticaIme") ?: ""
                    savedVrijediDo = doc.getString("karticaVrijediDo") ?: ""
                    savedBrend = doc.getString("karticaBrend") ?: ""
                }
            }
    }

    // Priprema osmdroid mapu i traži lokaciju
    LaunchedEffect(Unit) {
        Configuration.getInstance()
            .load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        provjeriIUkljuciLokaciju()
    }
    Scaffold(
        containerColor = Graphite,
        // Dugme za brzu vožnju, skriveno na ekranu profila
        floatingActionButton = {
            if (odabranaStavka != DonjaStavka.PROFIL) {
                FloatingActionButton(
                    onClick = { prikaziBrzaVoznjaDialog = true },
                    containerColor = ErrorRed,
                    contentColor = Color.White
                ){
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Brza vožnja",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        bottomBar = {
            DonjiMeni(
                odabranaStavka = if (prikaziMeniSheet) DonjaStavka.MENI else odabranaStavka,
                onOdaberi = { stavka ->
                    when (stavka) {
                        DonjaStavka.ISTORIJA -> onIstorijaVoznji()
                        DonjaStavka.MENI -> prikaziMeniSheet = true
                        DonjaStavka.PROFIL -> onOdabranaStavkaPromjena(stavka)
                        DonjaStavka.POCETNA -> onOdabranaStavkaPromjena(stavka)
                    }
                }
            )
        }
    ) { padding ->

        Box(modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .background(Graphite)) {

            if (odabranaStavka == DonjaStavka.PROFIL) {
                // Profil se prikazuje preko cijelog ekrana, a prazan pointerInput
// sprječava da dodiri prolaze do mape ispod
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f)
                        .background(Graphite)
                        .pointerInput(Unit) {}
                ) {
                ProfilEkran(
                    telefon=telefon,
                    prikaziForma = prikaziAerodromskuFormu,
                    onPrikaziFormaPromjena= onPrikaziAerodromskuFormuPromjena,
                    odabranTaksista=odabranTaksistaAerodrom,
                    onOdaberiTaksistu = onOdaberiTaksistuAerodrom,
                    onPonistitOdabirTaksiste= onPonistitOdabirAerodrom
                    )
            } }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(scrollState)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // mapa
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .shadow(8.dp, RoundedCornerShape(16.dp))
                            .background(GraphiteVariant, RoundedCornerShape(16.dp))
                            .padding(4.dp)
                    ) {
                        AndroidView(
                            factory = {
                                mapView.setTileSource(TileSourceFactory.MAPNIK)
                                mapView.setMultiTouchControls(true)
                                // Dok se mapa pomjera, roditeljski scroll se privremeno blokira, inače bi se pomjerao ekran umjesto mape
                                mapView.setOnTouchListener { v, event ->
                                    when (event.action) {
                                        android.view.MotionEvent.ACTION_DOWN,
                                        android.view.MotionEvent.ACTION_MOVE ->
                                            v.parent.requestDisallowInterceptTouchEvent(true)
                                        android.view.MotionEvent.ACTION_UP,
                                        android.view.MotionEvent.ACTION_CANCEL ->
                                            v.parent.requestDisallowInterceptTouchEvent(false)
                                    }
                                    false
                                }
                                mapView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // destinacija
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(6.dp, RoundedCornerShape(12.dp))
                            .background(GraphiteVariant, RoundedCornerShape(12.dp))
                            .padding(4.dp)
                    ) {
                        OutlinedTextField(
                            value = destinacijaInput,
                            onValueChange = { destinacijaInput = it },
                            label = { Text("Destinacija", color = TaxiYellow) },
                            placeholder = { Text("Unesite ulicu ili mjesto", color = LightGray) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = LightGray,
                                unfocusedTextColor = LightGray,
                                cursorColor = TaxiYellow,
                                focusedContainerColor = GraphiteVariant,
                                unfocusedContainerColor = GraphiteVariant,
                                focusedIndicatorColor = TaxiYellow,
                                unfocusedIndicatorColor = DarkGray,
                                focusedLabelColor = TaxiYellow,
                                unfocusedLabelColor = LightGray
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // opis
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(6.dp, RoundedCornerShape(12.dp))
                            .background(GraphiteVariant, RoundedCornerShape(12.dp))
                            .padding(4.dp)
                    ) {
                        OutlinedTextField(
                            value = opisInput,
                            onValueChange = { opisInput = it },
                            label = { Text("Opis (opciono)", color = TaxiYellow) },
                            placeholder = {
                                Text(
                                    "Unesite dodatne informacije",
                                    color = LightGray
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = LightGray,
                                unfocusedTextColor = LightGray,
                                cursorColor = TaxiYellow,
                                focusedContainerColor = GraphiteVariant,
                                unfocusedContainerColor = GraphiteVariant,
                                focusedIndicatorColor = TaxiYellow,
                                unfocusedIndicatorColor = DarkGray,
                                focusedLabelColor = TaxiYellow,
                                unfocusedLabelColor = LightGray
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (trebaAsistenciju) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFF1B5E20).copy(alpha = 0.25f)
                            ),
                            border = BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(Color(0xFF4CAF50).copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Notifications, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                                }
                                Column {
                                    Text(
                                        "Asistencija aktivna",
                                        color = Color(0xFF4CAF50),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Vozač će pomoći s prtljagom i ulaskom/izlaskom",
                                        color = LightGray,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // odaberi taksistu
                    Button(
                        onClick = { onOdaberiTaksistu() },
                        colors = ButtonDefaults.buttonColors(containerColor = GraphiteVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val t = odabranTaksista
                        Icon(
                            imageVector = Icons.Default.LocalTaxi,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = LightGray
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (odabranTaksista != null) "Promijeni taksistu" else "Odaberi taksistu (opciono)",
                            color = LightGray
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // prikaz odabranog taksiste
                    val trenutniOdabrani = odabranTaksista
                    if (trenutniOdabrani != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = SuccessGreen.copy(alpha = 0.15f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Odabrani taksista:", color = LightGray, fontSize = 12.sp)
                                    Text(
                                        "${trenutniOdabrani.ime} ${trenutniOdabrani.prezime}",
                                        color = TaxiYellow,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Vozilo: ${trenutniOdabrani.brojVozila}",
                                        color = LightGray,
                                        fontSize = 13.sp
                                    )
                                }
                                IconButton(onClick = { onPonistitOdabir() }) {
                                    Icon(Icons.Default.Close, contentDescription = "Poništi odabir", tint = LightGray)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // ok i nazad
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                // Adresa se pretvara u koordinate (Geocoder), pa se od OSRM-a traže rute do nje
                                val geocoder = Geocoder(context)
                                try {
                                    val destinacije =
                                        geocoder.getFromLocationName(destinacijaInput.text, 1)
                                    if (!destinacije.isNullOrEmpty() && trenutnaLokacija != null) {
                                        val loc = destinacije[0]
                                        destinacijaLokacija = GeoPoint(loc.latitude, loc.longitude)
                                        val start = trenutnaLokacija
                                        val end = destinacijaLokacija
                                        if (start != null && end != null) {
                                            val urlStr =
                                                "https://router.project-osrm.org/route/v1/driving/" +
                                                        "${start.longitude},${start.latitude};" +
                                                        "${end.longitude},${end.latitude}" +
                                                        "?overview=full&alternatives=true&geometries=geojson"
                                            // Mrežni poziv ide na pozadinskoj niti da se ne blokira glavna
                                            Thread {
                                                try {
                                                    Log.d("OSRM", "Šaljem zahtjev: $urlStr")
                                                    val url = URL(urlStr)
                                                    val conn =
                                                        url.openConnection() as HttpURLConnection
                                                    conn.requestMethod = "GET"
                                                    conn.connectTimeout = 10000
                                                    conn.readTimeout = 10000
                                                    conn.setRequestProperty(
                                                        "User-Agent",
                                                        "com.example.taxi/1.0"
                                                    )
                                                    conn.setRequestProperty(
                                                        "Accept",
                                                        "application/json"
                                                    )
                                                    conn.connect()

                                                    val responseCode = conn.responseCode
                                                    Log.d("OSRM", "Response kod: $responseCode")

                                                    if (responseCode != 200) {
                                                        porukaGreske =
                                                            "Server nije dostupan (kod: $responseCode)"
                                                        return@Thread
                                                    }

                                                    val reader =
                                                        BufferedReader(InputStreamReader(conn.inputStream))
                                                    val response = reader.readText()
                                                    reader.close()
                                                    conn.disconnect()

                                                    val json = JSONObject(response)
                                                    val routes = json.getJSONArray("routes")

                                                    if (routes.length() == 0) {
                                                        porukaGreske = "Nema pronađenih ruta."
                                                        return@Thread
                                                    }

                                                    val sveRuteList =
                                                        mutableListOf<List<GeoPoint>>()
                                                    val udaljenostRute = mutableListOf<Double>()
                                                    for (i in 0 until routes.length()) {
                                                        val route = routes.getJSONObject(i)
                                                        val coords = route.getJSONObject("geometry")
                                                            .getJSONArray("coordinates")
                                                        val geoPoints = mutableListOf<GeoPoint>()
                                                        for (j in 0 until coords.length()) {
                                                            val coord = coords.getJSONArray(j)
                                                            geoPoints.add(
                                                                GeoPoint(
                                                                    coord.getDouble(1),
                                                                    coord.getDouble(0)
                                                                )
                                                            )
                                                        }
                                                        sveRuteList.add(geoPoints)
                                                        udaljenostRute.add(route.getDouble("distance"))
                                                    }
                                                    // Bira se najkraća ruta (crta se deblje), a cijena je 0,002 KM po metru, tj. 2 KM po km

                                                    val shortestIndex =
                                                        udaljenostRute.indexOf(udaljenostRute.minOrNull()!!)
                                                    udaljenostKm =
                                                        udaljenostRute[shortestIndex] / 1000.0
                                                    cijenaKM = udaljenostRute[shortestIndex] * 0.002

                                                    sveRute = sveRuteList
                                                    odabranaRutaIndex = shortestIndex
                                                    prikaziDialog = true

                                                    mapView.overlays.removeAll { it is Marker || it is Polyline }
                                                    val markerStart = Marker(mapView).apply {
                                                        position = start
                                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                                        title = "Trenutna lokacija"
                                                        icon = napraviPin(context, OrangeAccent)
                                                    }
                                                    val markerDest = Marker(mapView).apply {
                                                        position = end
                                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                                        title = "Destinacija"
                                                        icon = napraviPin(context, ErrorRed)
                                                    }


                                                    val bojeRuta = listOf(
                                                        android.graphics.Color.GREEN,
                                                        android.graphics.Color.RED,
                                                        android.graphics.Color.BLUE,
                                                        android.graphics.Color.MAGENTA
                                                    )
                                                    sveRuteList.forEachIndexed { index, points ->
                                                        val polyline = Polyline().apply {
                                                            setPoints(points)
                                                            outlinePaint.color =
                                                                if (index == shortestIndex) bojeRuta[0]
                                                                else bojeRuta[(index % (bojeRuta.size - 1)) + 1]
                                                            outlinePaint.strokeWidth =
                                                                if (index == shortestIndex) 8f else 4f
                                                        }
                                                        mapView.overlays.add(polyline)
                                                    }
                                                    mapView.overlays.add(markerStart)
                                                    mapView.overlays.add(markerDest)
                                                    mapView.invalidate()

                                                } catch (e: Exception) {
                                                    Log.e(
                                                        "OSRM",
                                                        "Greška: ${e.javaClass.simpleName} - ${e.message}"
                                                    )
                                                    porukaGreske =
                                                        "Greška OSRM API: ${e.localizedMessage}"
                                                }
                                            }.start()
                                        } else porukaGreske = "Lokacije nisu dostupne."
                                    } else porukaGreske =
                                        "Molimo unesite važeću destinaciju i uključite lokaciju."
                                } catch (e: Exception) {
                                    porukaGreske =
                                        "Greška prilikom pronalaska lokacije: ${e.localizedMessage}"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TaxiYellow),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) { Text("OK", color = NavyBlue, fontWeight = FontWeight.Medium) }

                        Button(
                            onClick = onVratiSe,
                            colors = ButtonDefaults.buttonColors(containerColor = DarkGray),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) { Text("Nazad", color = LightGray, fontWeight = FontWeight.Medium) }
                    }

                    Spacer(modifier = Modifier.height(88.dp))

                }



        // snackbar
            uspjesnoNaruceno?.let { msg ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp, start = 16.dp, end = 16.dp),
                    containerColor = SuccessGreen,
                    action = {
                        TextButton(onClick = { uspjesnoNaruceno = null }) {
                            Text("OK", color = Color.White)
                        }
                    }
                ) { Text(msg, color = Color.White) }
            }

    }
}

    // Dijalog brze vožnje: narudžba ide najbližem dostupnom taksisti (TaxiViewModel.brzaVoznja)
    if (prikaziBrzaVoznjaDialog) {
        AlertDialog(
            onDismissRequest = { prikaziBrzaVoznjaDialog = false },
            containerColor = GraphiteVariant,
            title = { NaslovSaIkonom(Icons.Default.Bolt, "Brza vožnja", ErrorRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Taksista će doći na vašu trenutnu lokaciju.", color = LightGray)
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFCC0000).copy(alpha = 0.15f)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {

                            Text("Startna cijena: 3.00 KM.", color = LightGray, fontSize = 13.sp)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFFAA00),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Konačna cijena se saopštava po završetku vožnje. 1km = 2KM",
                            color = Color(0xFFFFAA00),
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        "Narudžba ide najbližem dostupnom taksisti.",
                        color = SuccessGreen,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prikaziBrzaVoznjaDialog = false
                        Log.d("BRZA_TEST", "Kliknuto Potvrdi, trenutnaLokacija = $trenutnaLokacija")
                        if (trenutnaLokacija == null) {
                            porukaGreske = "Lokacija nije dostupna."
                            return@TextButton
                        }
                        viewModel.brzaVoznja(
                            telefon = telefon,
                            trebaAsistenciju = trebaAsistenciju,
                            lokacijaPolaska = getAddressFromCoordinates(trenutnaLokacija, context),
                            putnikLat = trenutnaLokacija?.latitude ?: 0.0,
                            putnikLng = trenutnaLokacija?.longitude ?: 0.0,
                            onSuccess = { uspjesnoNaruceno = "Brza vožnja naručena! Taksista dolazi." },
                            onFailure = { porukaGreske = it }
                        )
                    }
                ) {
                    Text("Potvrdi", color = ErrorRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { prikaziBrzaVoznjaDialog = false }) {
                    Text("Otkaži", color = LightGray)
                }
            }
        )
    }

    // Potvrda vožnje: vožnja se upisuje u Firestore, a nova se odbija dok traje prethodna
    if (prikaziDialog) {
        AlertDialog(
            onDismissRequest = { prikaziDialog = false },
            containerColor = GraphiteVariant,
            title = { Text("Potvrda vožnje", color = TaxiYellow, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Udaljenost: %.2f km\nUkupna cijena: %.2f KM".format(udaljenostKm, cijenaKM),
                    color = LightGray
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val kreirana = viewModel.kreirajVoznju(
                        Voznja(
                            startLokacija = getAddressFromCoordinates(trenutnaLokacija, context),
                            destinacija = getAddressFromCoordinates(destinacijaLokacija, context),
                            udaljenostM = udaljenostKm * 1000,
                            cijenaKM = cijenaKM,
                            opis = opisInput.text
                        )
                    )
                    if (kreirana) {
                        uspjesnoNaruceno = "Vožnja uspješno naručena."
                        porukaGreske = null
                        viewModel.dodajVoznjuUBazu(
                            telefon = telefon,
                            lokacijaPolaska = getAddressFromCoordinates(trenutnaLokacija, context),
                            lokacijaDolaska = getAddressFromCoordinates(destinacijaLokacija, context),
                            udaljenost = udaljenostKm * 1000,
                            cijena = cijenaKM,
                            opis = opisInput.text,
                            zeljenTaksistaSifra = odabranTaksista?.sifra ?: "",
                            trebaAsistenciju = trebaAsistenciju,
                            onSuccess = {},
                            onFailure = { porukaGreske = it }
                        )
                        nacrt.ocistiVoznju()
                    } else {
                        porukaGreske = "Ne možete naručiti novu vožnju dok traje prethodna."
                        uspjesnoNaruceno = null
                    }
                    prikaziDialog = false
                }) { Text("Potvrdi", color = TaxiYellow) }
            },
            dismissButton = {
                TextButton(onClick = { prikaziDialog = false }) {
                    Text("Otkaži", color = LightGray)
                }
            }
        )
    }

    // Dialog vozača
    if (prikaziVozacDialog) {
        AlertDialog(
            onDismissRequest = { prikaziVozacDialog = false },
            containerColor = GraphiteVariant,
            title = {
                Text("Vaš taksista dolazi!", color = TaxiYellow, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "$imeVozacaState $prezimeVozacaState",
                        color = LightGray,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalTaxi,
                            contentDescription = null,
                            tint = LightGray,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Broj vozila: $brojVozilaState",
                            color = LightGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    if (tipVoznjeState == "AERODROMSKA") {
                        Text(
                            "Vaš taksista je preuzeo aerodromsku rezervaciju.",
                            color = TaxiYellow,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            "Stiže za: $minuteState min",
                            color = TaxiYellow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { prikaziVozacDialog = false }) {
                    Text("OK", color = TaxiYellow)
                }
            }
        )
    }

    // Recenzije
    if (prikaziRecenzijuDialog) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = GraphiteVariant,
            title = {
                Text("Vožnja završena!", color = TaxiYellow, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Ocijenite Vašu vožnju:",
                        color = LightGray,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        (1..5).forEach { broj ->
                            Icon(
                                imageVector = if (broj <= ocjena) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = if (broj <= ocjena) TaxiYellow else BorderMuted,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { ocjena = broj }
                                    .padding(4.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = komentarInput,
                        onValueChange = { komentarInput = it },
                        label = { Text("Komentar (opciono)", color = TaxiYellow) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = LightGray,
                            unfocusedTextColor = LightGray,
                            cursorColor = TaxiYellow,
                            focusedContainerColor = GraphiteVariant,
                            unfocusedContainerColor = GraphiteVariant,
                            focusedIndicatorColor = TaxiYellow,
                            unfocusedIndicatorColor = DarkGray,
                            focusedLabelColor = TaxiYellow,
                            unfocusedLabelColor = LightGray
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (ocjena > 0) {
                            firestore.collection("recenzije").add(
                                mapOf(
                                    "telefon" to telefon,
                                    "ocjena" to ocjena,
                                    "komentar" to komentarInput,
                                    "vrijeme" to System.currentTimeMillis(),
                                    "vozacId" to trenutniVozacId
                                )
                            )
                            prikaziRecenzijuDialog = false
                            ocjena = 0
                            komentarInput = ""
                            uspjesnoNaruceno = "Hvala na recenziji!"
                        }
                    }
                ) { Text("Pošalji", color = TaxiYellow) }
            },
            dismissButton = {
                TextButton(onClick = {
                    prikaziRecenzijuDialog = false
                    ocjena = 0
                    komentarInput = ""
                }) { Text("Preskoči", color = LightGray) }
            }
        )
    }

    // Šalje link na Google Maps sa trenutnom lokacijom preko sistemskog izbora
// aplikacije, a kontakt se pamti za sljedeći put
    if (prikaziSOSDialog) {
        AlertDialog(
            onDismissRequest = { prikaziSOSDialog = false },
            containerColor = GraphiteVariant,
            title = { NaslovSaIkonom(Icons.Default.Warning, "SOS", ErrorRed) } ,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Poruka s vašom lokacijom bit će poslana na ovaj broj:",
                        color = LightGray
                    )
                    OutlinedTextField(
                        value = sosKontakt,
                        onValueChange = { sosKontakt = it },
                        label = { Text("Broj telefona kontakta", color = TaxiYellow) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = LightGray,
                            unfocusedTextColor = LightGray,
                            cursorColor = TaxiYellow,
                            focusedContainerColor = GraphiteVariant,
                            unfocusedContainerColor = GraphiteVariant,
                            focusedIndicatorColor = TaxiYellow,
                            unfocusedIndicatorColor = DarkGray,
                            focusedLabelColor = TaxiYellow,
                            unfocusedLabelColor = LightGray
                        )
                    )
                    if (sosKontakt.isNotEmpty()) {
                        Text(
                            "Kontakt je sačuvan za sljedeći put.",
                            color = SuccessGreen,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lokacija = trenutnaLokacija
                        val cistiBroj = sosKontakt.filter { it.isDigit() || it == '+' }

                        if (lokacija != null && cistiBroj.isNotBlank()) {
                            context.getSharedPreferences("sos_prefs", Context.MODE_PRIVATE)
                                .edit()
                                .putString("sos_kontakt", cistiBroj)
                                .apply()

                            val poruka = "🆘 SOS! " +
                                    "Moja trenutna lokacija: " +
                                    "https://www.google.com/maps?q=${lokacija.latitude},${lokacija.longitude}"

                            Log.d("SOS_TEST", "Poruka koja se salje: $poruka")

                            val sendIntent = android.content.Intent().apply {
                                action = android.content.Intent.ACTION_SEND
                                putExtra(android.content.Intent.EXTRA_TEXT, poruka)
                                type = "text/plain"
                            }

                            val shareIntent = android.content.Intent.createChooser(
                                sendIntent,
                                "Pošalji SOS putem:"
                            )

                            try {
                                context.startActivity(shareIntent)
                                prikaziSOSDialog = false
                            } catch (e: Exception) {
                                porukaGreske = "Greška: Aplikacija za slanje nije pronađena."
                            }
                        } else {
                            porukaGreske = "Provjerite broj kontakta i lokaciju."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Red
                    )
                ) {
                    Text("POŠALJI SOS", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { prikaziSOSDialog = false }
                ) {
                    Text("Otkaži", color = LightGray)
                }
            }
        )
    }
    if (prikaziAsistencijaDialog) {
        AlertDialog(
            onDismissRequest = { prikaziAsistencijaDialog = false },
            containerColor = GraphiteVariant,
            title = { NaslovSaIkonom(Icons.Default.Notifications, "Trebam asistenciju?", TaxiYellow) },
            text = {
                Text(
                    if (trebaAsistenciju)
                        "Asistencija će biti isključena za sljedeću vožnju."
                    else
                        "Vozač će biti obaviješten da trebate pomoć s prtljagom ili ulaskom/izlaskom.",
                    color = LightGray
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    trebaAsistenciju = !trebaAsistenciju
                    context.getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
                        .edit().putBoolean("treba_asistenciju", trebaAsistenciju).apply()
                    prikaziAsistencijaDialog = false
                }) {
                    Text(
                        if (trebaAsistenciju) "Isključi" else "Potvrdi",
                        color = TaxiYellow,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { prikaziAsistencijaDialog = false }) {
                    Text("Otkaži", color = LightGray)
                }
            }
        )
    }
    if (prikaziMeniSheet) {
        val meniSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { prikaziMeniSheet = false },
            sheetState = meniSheetState,
            containerColor = GraphiteVariant
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Meni", color = AccentPeach, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 12.dp))

                MeniStavka(Icons.Default.Warning, "SOS Pomoć", "Pošalji lokaciju kontaktu", ErrorRed) {
                    prikaziMeniSheet = false
                    prikaziSOSDialog = true
                }
                MeniStavka(Icons.Default.CreditCard, if (karticaSacuvana) "Moja kartica" else "Dodaj karticu", "Podaci o plaćanju", LightGray) {
                    prikaziMeniSheet = false
                    prikaziKarticaDrawer = true
                }
                MeniStavka(Icons.Default.Notifications, "Trebam asistenciju", if (trebaAsistenciju) "Aktivno" else "Pomoć s prtljagom", LightGray) {
                    prikaziMeniSheet = false
                    prikaziAsistencijaDialog = true
                }
            }
        }
    }
    // Demo verzija: puni broj kartice i CVV se ne čuvaju, u bazu idu samo
// zadnje 4 cifre, ime vlasnika, datum i brend
    if (prikaziKarticaDrawer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var lokalBroj by remember(karticaSacuvana) { mutableStateOf("") }
        var lokalIme by remember(karticaSacuvana) { mutableStateOf(savedImeVlasnika) }
        var lokalExp by remember(karticaSacuvana) { mutableStateOf(savedVrijediDo) }
        var lokalCvv by remember(karticaSacuvana) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { prikaziKarticaDrawer = false },
            sheetState = sheetState,
            containerColor = Color(0xFF1E1E2E)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NaslovSaIkonom(Icons.Default.CreditCard, "Podaci kartice", TaxiYellow, 18.sp)

                if (karticaSacuvana) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF185FA5).copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("$savedBrend sačuvana", color = SuccessGreen, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "•••• •••• •••• $savedBrojKartice",
                                color = LightGray, fontSize = 16.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            )
                            Text(savedImeVlasnika, color = LightGray, fontSize = 13.sp)
                            Text("Važi do: $savedVrijediDo", color = LightGray, fontSize = 13.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { karticaSacuvana = false },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = OrangeAccent),
                        border = BorderStroke(1.dp, OrangeAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Uredi karticu") }

                    TextButton(
                        onClick = {
                            firestore.collection("korisnici").document(telefon)
                                .update(
                                    mapOf(
                                        "karticaSacuvana" to false,
                                        "karticaPoslednje4" to "",
                                        "karticaIme" to "",
                                        "karticaVrijediDo" to "",
                                        "karticaBrend" to ""
                                    )
                                ).addOnSuccessListener {
                                    savedBrojKartice = ""; savedImeVlasnika = ""
                                    savedVrijediDo = ""; savedBrend = ""
                                    karticaSacuvana = false
                                }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Obriši karticu", color = ErrorRed) }

                } else {
                    Text(
                        "Demo verzija: puni broj kartice i CVV se ne čuvaju.",
                        color = LightGray, fontSize = 12.sp
                    )

                    OutlinedTextField(
                        value = lokalBroj,
                        onValueChange = { input ->
                            val samo = input.filter { it.isDigit() }.take(16)
                            lokalBroj = samo.chunked(4).joinToString(" ")
                        },
                        label = { Text("Broj kartice", color = TaxiYellow) },
                        placeholder = { Text("4242 4242 4242 4242", color = TextMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = lokalBroj.replace(" ", "").length == 16 && !luhnValidan(lokalBroj),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        colors = karticaFieldColors()
                    )

                    OutlinedTextField(
                        value = lokalIme,
                        onValueChange = { lokalIme = it.uppercase() },
                        label = { Text("Ime vlasnika", color = TaxiYellow) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = karticaFieldColors()
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = lokalExp,
                            onValueChange = { input ->
                                val samo = input.filter { it.isDigit() }.take(4)
                                lokalExp = if (samo.length >= 3) samo.take(2) + "/" + samo.drop(2) else samo
                            },
                            label = { Text("Važi do", color = TaxiYellow) },
                            placeholder = { Text("MM/GG", color = TextMuted) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            colors = karticaFieldColors()
                        )
                        OutlinedTextField(
                            value = lokalCvv,
                            onValueChange = { lokalCvv = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("CVV", color = TaxiYellow) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            colors = karticaFieldColors()
                        )
                    }

                    val formaOk = luhnValidan(lokalBroj) &&
                            lokalIme.trim().length >= 2 &&
                            datumValidan(lokalExp) &&
                            lokalCvv.length >= 3

                    Button(
                        onClick = {
                            val cistiBroj = lokalBroj.replace(" ", "")
                            val zadnje4 = cistiBroj.takeLast(4)
                            val brend = detektujBrend(cistiBroj)
                            val ime = lokalIme.trim()
                            val exp = lokalExp

                            firestore.collection("korisnici").document(telefon)
                                .set(
                                    mapOf(
                                        "karticaSacuvana" to true,
                                        "karticaPoslednje4" to zadnje4,
                                        "karticaIme" to ime,
                                        "karticaVrijediDo" to exp,
                                        "karticaBrend" to brend
                                    ),
                                    com.google.firebase.firestore.SetOptions.merge()
                                )
                                .addOnSuccessListener {
                                    savedBrojKartice = zadnje4
                                    savedImeVlasnika = ime
                                    savedVrijediDo = exp
                                    savedBrend = brend
                                    karticaSacuvana = true
                                }
                                .addOnFailureListener { e ->
                                    Log.e("KARTICA", "Firestore greška: ${e.message}", e)
                                    android.widget.Toast.makeText(
                                        context,
                                        "Greška: ${e.localizedMessage}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                        },
                        enabled = formaOk,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF185FA5),
                            disabledContainerColor = DarkGray
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Sačuvaj karticu", color = Color.White, fontWeight = FontWeight.Bold) }
                }

                TextButton(onClick = { prikaziKarticaDrawer = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Zatvori", color = LightGray)
                }
            }
        }
    }
}

@Composable
private fun MeniStavka(icon: ImageVector, naslov: String, opis: String, akcentBoja: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = akcentBoja,
            modifier = Modifier.size(24.dp)
        )
        Column {
            Text(naslov, color = akcentBoja, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(opis, color = BorderMuted, fontSize = 12.sp)
        }
    }
}
// Boji ikonu pina (ic_map_pin) zadatom bojom
private fun napraviPin(context: Context, boja: Color): android.graphics.drawable.Drawable? {
    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_map_pin) ?: return null
    val omotan = DrawableCompat.wrap(drawable.mutate())
    DrawableCompat.setTint(omotan, boja.toArgb())
    return omotan
}
// Luhnov algoritam: provjerava ispravnost broja kartice
private fun luhnValidan(broj: String): Boolean {
    val cifre = broj.filter { it.isDigit() }
    if (cifre.length != 16) return false
    var suma = 0
    cifre.reversed().forEachIndexed { i, c ->
        var d = c.digitToInt()
        if (i % 2 == 1) { d *= 2; if (d > 9) d -= 9 }
        suma += d
    }
    return suma % 10 == 0
}
// Brend se prepoznaje po početku broja (4 = Visa, 51–55 = Mastercard)
private fun detektujBrend(broj: String): String {
    val c = broj.filter { it.isDigit() }
    return when {
        c.startsWith("4") -> "Visa"
        c.take(2).toIntOrNull() in 51..55 -> "Mastercard"
        else -> "Kartica"
    }
}
// Kartica mora važiti najmanje do kraja tekućeg mjeseca
private fun datumValidan(exp: String): Boolean {
    if (exp.length != 5) return false
    val mm = exp.take(2).toIntOrNull() ?: return false
    val gg = exp.takeLast(2).toIntOrNull() ?: return false
    val cal = java.util.Calendar.getInstance()
    val trenutnaGodina = cal.get(java.util.Calendar.YEAR) % 100
    val trenutniMjesec = cal.get(java.util.Calendar.MONTH) + 1
    return mm in 1..12 && (gg > trenutnaGodina || (gg == trenutnaGodina && mm >= trenutniMjesec))
}
@Composable
private fun NaslovSaIkonom(
    ikona: ImageVector,
    tekst: String,
    boja: Color,
    velicinaTeksta: TextUnit = 20.sp
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(ikona, contentDescription = null, tint = boja, modifier = Modifier.size(24.dp))
        Text(tekst, color = boja, fontSize = velicinaTeksta, fontWeight = FontWeight.Bold)
    }
}
