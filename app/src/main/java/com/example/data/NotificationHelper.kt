package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    private const val CHANNEL_ID = "prizebond_alerts"
    private const val CHANNEL_NAME = "প্রাইজবন্ড পুরস্কার অ্যালার্ট"
    private const val MARKET_CHANNEL_ID = "marketplace_alerts"
    private const val MARKET_CHANNEL_NAME = "কেনাবেচা বিজ্ঞাপন অ্যালার্ট"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val winChannel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "প্রাইজবন্ড লটারি জয় ও পেইড অ্যালার্ট আপডেট"
            }
            val marketChannel = NotificationChannel(
                MARKET_CHANNEL_ID,
                MARKET_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "কেনাবেচা মার্কেটপ্লেসে নতুন বিজয়ী প্রাইজবন্ড বিজ্ঞাপনের আপডেট"
            }
            manager.createNotificationChannel(winChannel)
            manager.createNotificationChannel(marketChannel)
        }
    }

    fun showWinNotification(context: Context, title: String, message: String, notifId: Int = 1001) {
        postNotification(context, CHANNEL_ID, title, message, notifId, NotificationCompat.PRIORITY_HIGH)
    }

    fun showMarketplaceNotification(context: Context, title: String, message: String, notifId: Int) {
        postNotification(context, MARKET_CHANNEL_ID, title, message, notifId, NotificationCompat.PRIORITY_DEFAULT)
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        title: String,
        message: String,
        notifId: Int,
        priority: Int
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.img_prizebond_icon)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }
}
