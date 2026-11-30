package com.example.taxi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Prvi ekran aplikacije: korisnik bira da li je putnik ili taksista.
 * Izbor se vraća pozivaocu kao tekst: "individual" za putnika, "corporate" za taksistu.
 * Na osnovu toga aplikacija otvara odgovarajući dio (naručivanje vožnje ili prihvatanje vožnji).
 */
@Composable
fun NalogIzbor(onIzabranNalog: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Zdravo!",
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AccentPeach
        )
        Text(
            text = "Izaberite Vaš nalog",
            fontSize = 14.sp,
            color = LightGray,
            modifier = Modifier.padding(top = 8.dp, bottom = 40.dp)
        )

        // Putnik je vizuelno istaknut jer je to najčešći izbor
        NalogKartica(
            icona = Icons.Default.Person,
            naslov = "Putnik",
            opis = "Naruči vožnju",
            istaknuto = true,
            onClick = { onIzabranNalog("individual") }
        )

        Spacer(modifier = Modifier.height(16.dp))

        NalogKartica(
            icona = Icons.Default.DirectionsCar,
            naslov = "Taksista",
            opis = "Prihvati vožnje",
            istaknuto = false,
            onClick = { onIzabranNalog("corporate") }
        )
    }
}

/**
 * Jedna kartica za izbor naloga. Ista komponenta se koristi za oba izbora, a parametar
 * "istaknuto" mijenja boje, okvir i sjenu (naglašena kartica ima žuto-narandžasti okvir i sjenu).
 */
@Composable
private fun NalogKartica(
    icona: androidx.compose.ui.graphics.vector.ImageVector,
    naslov: String,
    opis: String,
    istaknuto: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth(0.8f)
            .height(84.dp)
            .shadow(
                elevation = if (istaknuto) 10.dp else 0.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = AccentPeach.copy(alpha = 0.25f),
                spotColor = AccentPeach.copy(alpha = 0.25f)
            )
            .background(GraphiteVariant, RoundedCornerShape(18.dp))
            .border(
                width = if (istaknuto) 1.5.dp else 1.dp,
                color = if (istaknuto) AccentPeach else BorderMuted,
                shape = RoundedCornerShape(18.dp)
            )
            // indication = null isključuje standardni "talasić" pri dodiru
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(
                    if (istaknuto) AccentPeach.copy(alpha = 0.15f) else BorderMuted.copy(alpha = 0.3f),
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icona,
                contentDescription = naslov,
                tint = if (istaknuto) AccentPeach else LightGray,
                modifier = Modifier.size(22.dp)
            )
        }
        Column {
            Text(
                naslov,
                color = if (istaknuto) AccentPeach else LightGray,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Text(opis, color = BorderMuted, fontSize = 11.sp)
        }
    }
}