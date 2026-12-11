package com.example.fcc.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        if (BuildConfig.FCC_UPDATE_BASE_URL.isBlank() || BuildConfig.FCC_UPDATE_PUBLIC_KEY.isBlank()) return false
        running.remove(params.jobId)?.cancel()
        running[params.jobId] = scope.launch {
            val success = try {
                val manager = requireNotNull(getSystemService(ConnectivityManager::class.java))
                val network = requireNotNull(if (Build.VERSION.SDK_INT >= 28) params.network else manager.activeNetwork)
                ReleaseController.backgroundCheck(applicationContext, BuildConfig.FCC_UPDATE_BASE_URL,
                    BuildConfig.FCC_UPDATE_PUBLIC_KEY, BuildConfig.VERSION_CODE, network,
                    prefetchApk = params.jobId == APK_JOB_ID,
                    networkAllowed = {
                        manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
                    })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                false
            }
            running.remove(params.jobId)
            jobFinished(params, !success)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val RESOURCE_JOB_ID = 0x46434355
        internal const val APK_JOB_ID = 0x46434356

        internal fun jobInfo(context: Context, id: Int): JobInfo {
            require(id == RESOURCE_JOB_ID || id == APK_JOB_ID)
            val info = JobInfo.Builder(id, ComponentName(context, ReleaseBackgroundJob::class.java))
                .setRequiredNetworkType(if (id == APK_JOB_ID) JobInfo.NETWORK_TYPE_UNMETERED else JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.HOURS.toMillis(6), TimeUnit.HOURS.toMillis(1))
                .setPersisted(true)
            if (Build.VERSION.SDK_INT >= 26) {
                info.setRequiresBatteryNotLow(true)
                info.setRequiresStorageNotLow(true)
            }
            return info.build()
        }

        internal fun schedule(context: Context) {
            // Scheduling failure must not prevent the chat or startup check.
            runCatching {
                val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
                for (id in listOf(RESOURCE_JOB_ID, APK_JOB_ID)) {
                    if (scheduler.getPendingJob(id) == null) scheduler.schedule(jobInfo(context, id))
                }
            }
        }
    }
}
