package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kutchmuslim.enterprise.MainActivity
import com.kutchmuslim.enterprise.R

/** Display only a generic push. Private safety details require an authenticated callable refresh. */
class KmcSafetyMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["screen"] != "safety") return
        val receiptId=message.data["receiptId"]
        val uid=FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null && receiptId != null &&
            Regex("[a-fA-F0-9-]{36}").matches(receiptId)) {
            SafetyRepository.confirmPushReceived(uid,receiptId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return
        val channel = "kmc_safety_updates"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channel,
                "KMC safety updates", NotificationManager.IMPORTANCE_HIGH))
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val action = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("KMC safety update")
            .setContentText("Open KMC to check your private safety circle.")
            .setContentIntent(action).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(4001, notification)
    }

    override fun onNewToken(token: String) {
        // Do not silently opt in. The member must explicitly re-enable in Safety.
        super.onNewToken(token)
    }
}
