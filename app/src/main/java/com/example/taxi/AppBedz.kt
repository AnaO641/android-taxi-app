package com.example.taxi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Logo aplikacije u okviru (bedž), koristi se na ekranima prijave.
 * Može biti zaobljen kvadrat ili krug.
 */
@Composable
fun AppBedz(
    velicina: Dp = 56.dp,
    zaobljenost: Dp = 16.dp,
    kruzno: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(velicina)
            .background(GraphiteVariant, if (kruzno) CircleShape else RoundedCornerShape(zaobljenost))
            .border(1.dp, BorderMuted, if (kruzno) CircleShape else RoundedCornerShape(zaobljenost)),
        contentAlignment = Alignment.Center
    ) {
        // Ikona aplikacije je mipmap resurs, a Compose ga ne prikazuje direktno,
        // pa se prikazuje kroz klasični ImageView
        AndroidView(
            factory = { ctx ->
                android.widget.ImageView(ctx).apply {
                    setImageResource(R.mipmap.ic_launcher)
                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                }
            },
            modifier = Modifier
                .size(velicina * 0.75f)
                .clip(if (kruzno) CircleShape else RoundedCornerShape(zaobljenost * 0.7f))
        )
    }
}