package com.example.taxi

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
/**
 * Šalje običnu notifikaciju sa proizvoljnim naslovom i tekstom.
 * Koristi se za opšte obavijesti korisniku (npr. status vožnje).
 */
fun sendTaxiNotification(context: Context, title: String, message: String) {
    val channelId = "taxi_channel"

    // Od Androida 8 (API 26) notifikacija se ne prikazuje ako kanal ne postoji.
    // Ponovno kreiranje istog kanala je bezopasno, pa se može pozivati svaki put.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channelName = "Taxi Notifications"
        val channelDescription = "Obavijesti za taksi aplikaciju"
        val importance = NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(channelId, channelName, importance)
        channel.description = channelDescription
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    // Builder postepeno slaže sve dijelove notifikacije prije slanja sistemu
    val builder = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle(title)
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
    ) return // korisnik nije dao dozvolu, ne šalji
    with(NotificationManagerCompat.from(context)) {
        // ID 1: nova notifikacija sa istim ID-jem zamjenjuje prethodnu umjesto da se nagomilava
        notify(1, builder.build())
    }
}

/**
 * Obavijest za slučaj kad taksista odbije vožnju.
 * Ima drugi ID (2), pa ne prebrisuje opštu notifikaciju iz funkcije iznad.
 */
fun sendTaxiUnavailableNotification(context: Context) {
    val channelId = "taxi_channel"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channelName = "Taxi Notifications"
        val channelDescription = "Obavijesti za taksi aplikaciju"
        val importance = NotificationManager.IMPORTANCE_DEFAULT
        val channel = NotificationChannel(channelId, channelName, importance)
        channel.description = channelDescription
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    val builder = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Taksi obavijest")
        .setContentText("Taksista trenutno nije dostupan. Pokušajte kasnije.")
        // Na Androidu 8+ važnost određuje kanal (gore je IMPORTANCE_DEFAULT),
        // pa ovaj prioritet djeluje samo na starijim verzijama
        .setPriority(NotificationCompat.PRIORITY_HIGH)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED
    ) return // korisnik nije dao dozvolu, ne šalji
    with(NotificationManagerCompat.from(context)) {
        notify(2, builder.build())
    }
}