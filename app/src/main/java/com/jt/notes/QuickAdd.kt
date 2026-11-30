package com.jt.notes

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.jt.notes.data.Note
import com.jt.notes.data.NotesDb
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * A quiet notification with a typing box. Pull the shade down, tap "Add note",
 * type, send: the text becomes a new note. The notification then posts again
 * so the box is ready for the next one. It survives a reboot through the boot
 * receiver, like the pinned note.
 */
object QuickAdd {
    const val CHANNEL_ID = "quick_add"
    private const val NOTIFICATION_ID = 987654322
    private const val PREF_ENABLED = "quick_add_enabled"
    const val ACTION_ADD = "com.jt.notes.QUICK_ADD"
    const val KEY_TEXT = "quick_add_text"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences("prefs", Context.MODE_PRIVATE).getBoolean(PREF_ENABLED, false)

    fun enable(context: Context) {
        context.getSharedPreferences("prefs", Context.MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, true).apply()
        post(context)
    }

    fun disable(context: Context) {
        context.getSharedPreferences("prefs", Context.MODE_PRIVATE).edit().putBoolean(PREF_ENABLED, false).apply()
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun restoreAfterBoot(context: Context) {
        if (isEnabled(context)) post(context)
    }

    fun post(context: Context) {
        ensureChannel(context)
        val remoteInput = RemoteInput.Builder(KEY_TEXT).setLabel("Type a note").build()
        // Reply actions need a mutable PendingIntent so the typed text can be attached.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val addIntent = Intent(context, QuickAddReceiver::class.java)
            .setAction(ACTION_ADD)
            .setPackage(context.packageName)
        val addPending = PendingIntent.getBroadcast(context, 0, addIntent, flags)
        val action = NotificationCompat.Action.Builder(0, "Add note", addPending)
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()
        val openPending = PendingIntent.getActivity(
            context, NOTIFICATION_ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_note)
            .setContentTitle("Quick note")
            .setContentText("Tap Add note, then type")
            .setContentIntent(openPending)
            .addAction(action)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Quick add", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "A notification with a box for jotting a note" },
            )
        }
    }
}

class QuickAddReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QuickAdd.ACTION_ADD) return
        val text = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(QuickAdd.KEY_TEXT)?.toString()?.trim().orEmpty()
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (text.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    NotesDb.get(app).dao().insertNote(
                        Note(
                            uuid = UUID.randomUUID().toString(),
                            body = text,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                }
            } finally {
                // Re-post even when empty so the sending spinner clears.
                if (QuickAdd.isEnabled(app)) QuickAdd.post(app)
                pending.finish()
            }
        }
    }
}
