package com.example.impulse

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.impulse.data.Purchase

/** Планирует локальное напоминание на момент окончания паузы. */
object PurchaseReminderScheduler {
    private const val ACTION_PREFIX = "com.example.impulse.PURCHASE_REMINDER."

    fun schedule(context: Context, purchase: Purchase) {
        if (purchase.endTime <= System.currentTimeMillis()) return
        val intent = Intent(context, PurchaseReminderReceiver::class.java).apply {
            action = ACTION_PREFIX + purchase.id
            putExtra(PurchaseReminderReceiver.EXTRA_PURCHASE_NAME, purchase.name)
            putExtra(PurchaseReminderReceiver.EXTRA_PURCHASE_ID, purchase.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            purchase.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, purchase.endTime, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, purchase.endTime, pendingIntent)
        }
    }

    fun scheduleAll(context: Context, purchases: List<Purchase>) {
        purchases.forEach { schedule(context, it) }
    }

    fun cancel(context: Context, purchaseId: String) {
        val intent = Intent(context, PurchaseReminderReceiver::class.java).apply {
            action = ACTION_PREFIX + purchaseId
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            purchaseId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}

class PurchaseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val purchaseName = intent.getStringExtra(EXTRA_PURCHASE_NAME) ?: "Покупка"
        val purchaseId = intent.getStringExtra(EXTRA_PURCHASE_ID) ?: purchaseName
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Напоминания IMPULSE",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Напоминания об окончании паузы перед покупкой"
            }
            notificationManager.createNotificationChannel(channel)
        }

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Время принять решение")
            .setContentText("Пауза завершилась: $purchaseName")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Пауза перед покупкой «$purchaseName» завершилась. Открой IMPULSE и прими решение."))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            purchaseId.hashCode() and 0x7fffffff,
            notification
        )
    }

    companion object {
        const val EXTRA_PURCHASE_NAME = "purchase_name"
        const val EXTRA_PURCHASE_ID = "purchase_id"
        private const val CHANNEL_ID = "impulse_purchase_reminders"
    }
}
