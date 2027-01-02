package com.haithamassoli.aywabayan.ui.listening

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import co.touchlab.kermit.Logger
import com.haithamassoli.aywabayan.ui.R
import com.haithamassoli.aywabayan.ui.navigation.openAppIntent
import com.haithamassoli.aywabayan.ui.resources.Res
import com.haithamassoli.aywabayan.ui.resources.downloads_background
import com.haithamassoli.aywabayan.ui.resources.downloads_background_detail
import com.haithamassoli.aywabayan.ui.resources.downloads_title
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext

private const val CHANNEL = "downloads"
private const val NOTICE = 203
private const val JOB = 1

/**
 * Android freezes an app about a minute after another one took its place, and the work with it. From Android 14 on a job
 * of the kind made for a download that the reader asked for keeps it running, and has to say so in a notification. Before
 * it, and where the system refuses the job, the work goes on for that minute and when the reader is back.
 */
internal actual suspend fun inBackgroundTime(work: suspend () -> Boolean): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return work()
    val context = GlobalContext.get().get<Context>().applicationContext
    val notice = TransferService.notice(context)
    return TransferService.hold.during({ TransferService.schedule(context, notice) }, work)
}

/** One claim for all the work under way: made with the first, given back after the last. */
internal class SharedHold {
    private var count = 0
    private var release: (() -> Unit)? = null

    /** @param claim returns how to give it back. */
    suspend fun during(
        claim: () -> () -> Unit,
        work: suspend () -> Boolean,
    ): Boolean {
        // In one step with the count: work that begins as the last one ends would lose its claim to the release.
        synchronized(this) { if (count++ == 0) release = claim() }
        try {
            return work()
        } finally {
            synchronized(this) { if (--count == 0) release?.invoke() }
        }
    }
}

/** Does no work itself: while it runs, Android lets the downloads of the process go on. */
internal class TransferService : JobService() {
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onStartJob(params: JobParameters): Boolean {
        // The process was started again without its downloads, which wait for the reader to ask again.
        val shown = current ?: return false
        setNotification(params, NOTICE, shown, JOB_END_NOTIFICATION_POLICY_REMOVE)
        return true
    }

    /** Without a network, or when the system needs the memory. It may come back: the downloads say when they are over. */
    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        val hold = SharedHold()

        private var current: Notification? = null

        suspend fun notice(context: Context): Notification {
            val name = getString(Res.string.downloads_title)
            context
                .getSystemService<NotificationManager>()
                ?.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW))
            val open = context.openAppIntent()
            return Notification
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(Res.string.downloads_background))
                .setContentText(getString(Res.string.downloads_background_detail))
                .setContentIntent(
                    open?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) },
                ).setCategory(Notification.CATEGORY_PROGRESS)
                .setOnlyAlertOnce(true)
                .build()
        }

        @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        fun schedule(
            context: Context,
            notice: Notification,
        ): () -> Unit {
            val jobs = context.getSystemService<JobScheduler>()
            val job =
                JobInfo
                    .Builder(JOB, ComponentName(context, TransferService::class.java))
                    .setUserInitiated(true)
                    // Any network, as the downloads themselves: the reader chose the moment.
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build()
            current = notice
            val taken =
                try {
                    jobs?.schedule(job) == JobScheduler.RESULT_SUCCESS
                } catch (e: IllegalStateException) {
                    Logger.w(e) { "The system has no room for a job" }
                    false
                } catch (e: SecurityException) {
                    Logger.w(e) { "The system allows no job" }
                    false
                }
            if (!taken) Logger.i { "The downloads run without a job" }
            return {
                current = null
                jobs?.cancel(JOB)
            }
        }
    }
}
