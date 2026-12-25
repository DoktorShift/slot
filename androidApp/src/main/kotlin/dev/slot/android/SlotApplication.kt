package dev.slot.android

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.content.pm.PackageManager
import android.os.Build
import dev.slot.core.android.AndroidPlatform
import dev.slot.core.model.Job
import dev.slot.core.model.SlotApp
import dev.slot.core.net.StoreConfig
import dev.slot.core.publish.Slot
import dev.slot.ui.Pictures
import dev.slot.ui.res.Res
import dev.slot.ui.res.notify_attention
import dev.slot.ui.res.notify_live
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Lives as long as slot's process, so a publication goes on when the window is gone. */
class SlotApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val signer by lazy { PhoneSigner(this) }
    val slot by lazy { Slot(AndroidPlatform(this, signer), StoreConfig.Zapstore, Pictures, scope) }

    /** True while the person is looking at slot. */
    val visible = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        val notes = getSystemService(NotificationManager::class.java)
        notes.createNotificationChannel(NotificationChannel(NEWS, getString(R.string.channel_news), NotificationManager.IMPORTANCE_DEFAULT).apply { description = getString(R.string.channel_news_about) })
        notes.createNotificationChannel(NotificationChannel(WORK, getString(R.string.channel_work), NotificationManager.IMPORTANCE_LOW).apply { description = getString(R.string.channel_work_about); setShowBadge(false) })
        CarryOn.everyWeek(this)
        // Offered when slot's icon is held down.
        runCatching {
            val add = ShortcutInfo.Builder(this, "add").setShortLabel(getString(R.string.shortcut_add)).setIcon(Icon.createWithResource(this, R.drawable.ic_add))
                .setIntent(Intent(this, MainActivity::class.java).setAction(ADD)).build()
            getSystemService(ShortcutManager::class.java).dynamicShortcuts = listOf(add)
        }
        scope.launch {
            slot.loaded.first { it }
            launch { slot.state.map { s -> s.apps.any { it.job?.moving == true } }.distinctUntilChanged().collect { if (it) CarryOn.now(this@SlotApplication) } }
            tell()
        }
    }

    /** Tells about a finished or stuck publication, but only while slot isn't on screen. */
    private suspend fun tell() {
        var before = emptyMap<String, Pair<Boolean, Boolean>>()
        slot.state.collect { s ->
            val now = s.apps.associate { it.id to ((it.job?.finished == true) to (it.job?.trouble?.needsPerson == true)) }
            for (a in s.apps) {
                val old = before[a.id] ?: continue
                val new = now.getValue(a.id)
                if (visible.value) continue
                if (new.first && !old.first) note(a, getString(Res.string.notify_live, a.name))
                else if (new.second && !old.second) note(a, getString(Res.string.notify_attention, a.name))
            }
            before = now
        }
    }

    private fun note(app: SlotApp, title: String) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val note = android.app.Notification.Builder(this, NEWS).setSmallIcon(R.drawable.ic_note).setColor(getColor(R.color.slot_accent))
            .setContentTitle(title).setAutoCancel(true).setContentIntent(open(this, app.id)).build()
        getSystemService(NotificationManager::class.java).notify(app.id, 1, note)
    }

    companion object {
        const val NEWS = "news"
        const val WORK = "work"
        const val APP = "dev.slot.app"
        const val ADD = "dev.slot.ADD"

        fun open(context: Context, appId: String?): PendingIntent = PendingIntent.getActivity(
            context, appId.hashCode(), Intent(context, MainActivity::class.java).putExtra(APP, appId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Work slot can do by itself right now, without the person and without a long wait. */
val Job.moving: Boolean get() = !finished && (trouble == null || trouble!!.automatic && nextTryAt - System.currentTimeMillis() / 1000 < 60)

/** Work slot can do by itself, now or later. */
val Job.waiting: Boolean get() = !finished && trouble?.automatic != false
