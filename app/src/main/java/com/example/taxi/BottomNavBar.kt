package com.example.taxi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Stavke donje trake za navigaciju na ekranu putnika
enum class DonjaStavka(val naziv: String) {
    POCETNA("Početna"),
    ISTORIJA("Istorija"),
    PROFIL("Profil"),
    MENI("Meni")
}

/**
 * Donja traka sa četiri stavke. Ne zna šta koja stavka radi, samo javlja
 * koja je odabrana, a ekran koji je koristi odlučuje šta će se desiti.
 */
@Composable
fun DonjiMeni(
    odabranaStavka: DonjaStavka,
    onOdaberi: (DonjaStavka) -> Unit
) {
    NavigationBar(
        containerColor = GraphiteVariant,
        // Bez dodatnog razmaka ispod trake, jer ga Scaffold već obračunava
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        val stavke = listOf(
            Triple(DonjaStavka.POCETNA, Icons.Default.Home, "Početna"),
            Triple(DonjaStavka.ISTORIJA, Icons.Default.History, "Istorija"),
            Triple(DonjaStavka.PROFIL, Icons.Default.Person, "Profil"),
            Triple(DonjaStavka.MENI, Icons.Default.Menu, "Meni")
        )

        stavke.forEach { (stavka, ikona, naziv) ->
            NavigationBarItem(
                selected = odabranaStavka == stavka,
                onClick = { onOdaberi(stavka) },
                icon = { Icon(ikona, contentDescription = naziv, modifier = Modifier.size(22.dp)) },
                label = { Text(naziv, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Graphite,
                    selectedTextColor = AccentPeach,
                    indicatorColor = AccentPeach,
                    unselectedIconColor = BorderMuted,
                    unselectedTextColor = BorderMuted
                )
            )
        }
    }
}