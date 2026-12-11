package com.example.fcc.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ReleaseBackgroundJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (BuildConfig.FCC_UPDATE_BASE_URL.isBlank() || BuildConfig.FCC_UPDATE_PUBLIC_KEY.isBlank()) return false
        running?.cancel()
        running = scope.launch {
            val success = try {
                val network = getSystemService(ConnectivityManager::class.java)
                ReleaseController.backgroundCheck(applicationContext, BuildConfig.FCC_UPDATE_BASE_URL,
                    BuildConfig.FCC_UPDATE_PUBLIC_KEY, BuildConfig.VERSION_CODE,
                    prefetchApk = network != null && !network.isActiveNetworkMetered)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                false
            }
            running = null
            jobFinished(params, !success)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val JOB_ID = 0x46434355
        internal fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(context, ReleaseBackgroundJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(6), TimeUnit.HOURS.toMillis(1))
                .setPersisted(true)
            if (Build.VERSION.SDK_INT >= 26) {
                info.setRequiresBatteryNotLow(true)
                info.setRequiresStorageNotLow(true)
            }
            // Scheduling failure must not prevent the chat or startup check.
            runCatching { scheduler.schedule(info.build()) }
        }
    }
}
