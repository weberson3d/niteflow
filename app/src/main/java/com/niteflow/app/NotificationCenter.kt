package com.niteflow.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.time.Instant

internal object NotificationCenter {
    private const val MESSAGES = "niteflow_messages"
    private const val SOCIAL = "niteflow_social"
    private const val PRESENCE = "niteflow_presence"
    private const val MOVEMENT = "niteflow_movement"
    private const val PREFS = "notification_delivery"
    private const val SHOWN = "shown_ids"
    private val mutableEvents = MutableSharedFlow<NotificationRepository.RemoteNotification>(extraBufferCapacity = 64)
    val events = mutableEvents.asSharedFlow()

    fun createChannels(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            NotificationChannel(MESSAGES, "Mensagens", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Mensagens diretas de amigos"
                enableVibration(true)
            },
            NotificationChannel(SOCIAL, "Amizades", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Solicitações e confirmações de amizade"
            },
            NotificationChannel(PRESENCE, "Presença", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Entrada e saída confirmadas nos lugares"
            },
            NotificationChannel(MOVEMENT, "Movimento dos lugares", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Lugares mais movimentados do que o normal"
            }
        ))
    }

    /** Retorna true somente quando a notificação foi exibida ou já havia sido exibida. */
    fun show(context: Context, item: NotificationRepository.RemoteNotification): Boolean {
        mutableEvents.tryEmit(item)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val shown = prefs.getStringSet(SHOWN, emptySet()).orEmpty()
        if (item.id in shown) return true
        if (!canNotify(context)) return false
        createChannels(context)
        val channel = when (item.type) {
            "message" -> MESSAGES
            "friend_request", "friend_accepted" -> SOCIAL
            "presence" -> PRESENCE
            else -> MOVEMENT
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notification_id", item.id)
            putExtra("notification_type", item.type)
            item.placeId?.let { putExtra("place_id", it) }
            item.senderId?.let { putExtra("sender_id", it) }
        }
        val pending = PendingIntent.getActivity(
            context, item.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sender = if (item.type == "message") Person.Builder().setName(item.title).build() else null
        val style = sender?.let {
            NotificationCompat.MessagingStyle(Person.Builder().setName("Você").build())
                .addMessage(item.body, item.createdAt.toEpochMilli(), it)
        }
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_auria_notification)
            .setContentTitle(item.title)
            .setContentText(item.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setWhen(item.createdAt.toEpochMilli())
            .setGroup("niteflow_${item.type}")
            .setCategory(if (item.type == "message") NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_SOCIAL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(if (item.type == "message") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
        if (style != null) builder.setStyle(style).addPerson(sender)
        val notificationId = if (item.type == "message" && item.senderId != null) item.senderId.hashCode() else item.id.hashCode()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            return false
        }
        val updated = (shown + item.id).toList().takeLast(200).toSet()
        prefs.edit().putStringSet(SHOWN, updated).apply()
        return true
    }

    suspend fun showPresence(context: Context, entered: Boolean, placeId: String?, placeName: String?) {
        val session = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("presence_session", 0L).let { if (entered) System.currentTimeMillis() else it }
        if (entered) context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("presence_session", session).apply()
        NotificationRepository.enqueue(
            type = "presence",
            title = if (entered) "Presença confirmada" else "Você saiu do local",
            body = if (entered) "GPS confirmado em ${placeName ?: "este lugar"}." else "Os recursos exclusivos de ${placeName ?: "este lugar"} foram encerrados.",
            placeId = placeId,
            dedupeKey = "presence:${placeId ?: "none"}:$entered:$session"
        )
        sync(context)
    }

    suspend fun showMovement(context: Context, placeId: String, placeName: String, live: Int, normal: Int) {
        val hour = Instant.now().epochSecond / 3600
        NotificationRepository.enqueue(
            type = "movement",
            title = "$placeName está mais movimentado",
            body = "Movimento agora: $live% (normal para o horário: $normal%).",
            placeId = placeId,
            dedupeKey = "movement:$placeId:$hour"
        )
        sync(context)
    }

    suspend fun sync(context: Context) {
        val pending = NotificationRepository.sync()
        val delivered = pending.filter { show(context, it) }.map { it.id }
        NotificationRepository.markDelivered(delivered)
    }

    private fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
}
