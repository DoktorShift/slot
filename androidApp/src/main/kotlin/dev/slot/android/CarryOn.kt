package dev.slot.android

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.slot.core.publish.Slot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Finishes publications while slot isn't on screen, and comes back later when the store makes it wait. */
class CarryOn(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val slot = (applicationContext as SlotApplication).slot
        slot.load()
        if (inputData.getBoolean(WEEKLY, false)) {
            slot.tend(wait = true)
            return Result.success()
        }
        // Without this, Android ends the work after ten minutes. It may refuse, and then slot uses those ten.
        val long = try { setForeground(getForegroundInfo()); true } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
        withTimeoutOrNull(TimeUnit.MINUTES.toMillis(if (long) 90 else 9)) {
            coroutineScope {
                val tending = launch { slot.keepTending() }
                val label = if (long) launch { slot.state.map { working(slot) }.distinctUntilChanged().collect { runCatching { setForeground(info(it)) } } } else null
                slot.state.first { s -> s.apps.none { it.job?.moving == true } }
                tending.cancel()
                label?.cancel()
            }
        }
        later(slot)
        return Result.success()
    }

    private fun later(slot: Slot) {
        val next = slot.state.value.apps.mapNotNull { a -> a.job?.takeIf { it.waiting }?.nextTryAt }.minOrNull() ?: return
        val wait = (next - System.currentTimeMillis() / 1000).coerceIn(TimeUnit.MINUTES.toSeconds(15), TimeUnit.HOURS.toSeconds(6))
        WorkManager.getInstance(applicationContext).enqueueUniqueWork(
            LATER, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<CarryOn>().setConstraints(online).setInitialDelay(wait, TimeUnit.SECONDS).build(),
        )
    }

    private fun working(slot: Slot) = slot.state.value.apps.firstOrNull { it.job?.moving == true }?.name

    override suspend fun getForegroundInfo(): ForegroundInfo = info(working((applicationContext as SlotApplication).slot))

    private fun info(name: String?): ForegroundInfo {
        val c = applicationContext
        val note = Notification.Builder(c, SlotApplication.WORK).setSmallIcon(R.drawable.ic_note).setColor(c.getColor(R.color.slot_accent))
            .setContentTitle(c.getString(R.string.working, name ?: "")).setProgress(0, 0, true).setOngoing(true).setContentIntent(SlotApplication.open(c, null)).build()
        return ForegroundInfo(2, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        private const val NOW = "now"
        private const val LATER = "later"
        private const val WEEKLY = "weekly"
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun now(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOW, ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<CarryOn>().setConstraints(online).setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build(),
            )
        }

        /** Keeps proofs of ownership and version lists fresh for people who rarely open slot. */
        fun everyWeek(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WEEKLY, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CarryOn>(7, TimeUnit.DAYS).setConstraints(online).setInitialDelay(1, TimeUnit.DAYS).setInputData(androidx.work.Data.Builder().putBoolean(WEEKLY, true).build()).build(),
            )
        }
    }
}
