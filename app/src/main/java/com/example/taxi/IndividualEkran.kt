package com.example.taxi

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Početni ekran putnika: unos broja telefona. Dugme za naručivanje je
 * aktivno tek kad broj ima 9 cifara.
 */
@Composable
fun IndividualEkran(
    telefon: String,
    onTelefonPromjena: (String) -> Unit,
    onVratiSe: () -> Unit,
    onLokacija: () -> Unit,
    viewModel: AnonymousAuthViewModel = viewModel()
) {
    val isValidPhone = telefon.trim().length == 9
    val widthFraction = 0.82f


    // Putnik se anonimno prijavljuje čim se ekran otvori, bez ikakvog unosa
    LaunchedEffect(Unit) {
        viewModel.signInAnonymously("", "individual")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Graphite, Graphite.copy(alpha = 0.9f), GraphiteVariant)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(24.dp)
        ) {

            // Bedž sa aureolom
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

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                "Dobrodošli",
                fontSize = 20.sp,
                color = AccentPeach,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Unesite broj telefona za nastavak",
                fontSize = 12.sp,
                color = LightGray,
                modifier = Modifier.padding(top = 6.dp, bottom = 32.dp)
            )

            // Polje za unos telefona, prihvata samo cifre
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .shadow(6.dp, RoundedCornerShape(14.dp))
                    .background(GraphiteVariant, RoundedCornerShape(14.dp))
                    .border(1.dp, BorderMuted, RoundedCornerShape(14.dp))
            ) {
                OutlinedTextField(
                    value = telefon,
                    onValueChange = { newValue ->
                        if (newValue.all { it.isDigit() }) onTelefonPromjena(newValue)
                    },
                    label = { Text("Broj telefona", color = AccentPeach) },
                    placeholder = { Text("XXX XXX XXX", color = BorderMuted) },
                    trailingIcon = {
                        if (telefon.isNotEmpty()) {
                            IconButton(onClick = { onTelefonPromjena("") }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Obriši broj",
                                    tint = LightGray
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Dugme blago pulsira (animacija veličine) da privuče pažnju
            val infiniteTransition = rememberInfiniteTransition()
            val scale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.04f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = EaseInOutCubic),
                    repeatMode = RepeatMode.Reverse
                )
            )

            Button(
                onClick = { if (isValidPhone) onLokacija() },
                enabled = isValidPhone,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentPeach.copy(alpha = if (isValidPhone) 1f else 0.35f),
                    contentColor = Graphite
                ),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .height(52.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .shadow(
                        elevation = if (isValidPhone) 12.dp else 0.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = AccentPeach.copy(alpha = 0.35f),
                        spotColor = AccentPeach.copy(alpha = 0.35f)
                    )
            ) {
                Text("Naruči taksi", fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Indikator koraka
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.width(16.dp).height(4.dp).background(AccentPeach, RoundedCornerShape(2.dp)))
                Box(modifier = Modifier.width(4.dp).height(4.dp).background(BorderMuted, RoundedCornerShape(2.dp)))
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Nazad na izbor naloga
            TextButton(onClick = onVratiSe) {
                Text("Nazad", color = LightGray, fontSize = 14.sp)
            }
        }
    }
}