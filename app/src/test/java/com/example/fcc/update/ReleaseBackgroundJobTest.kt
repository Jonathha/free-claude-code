package com.example.fcc.update

import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ReleaseBackgroundJobTest {
    @Suppress("DEPRECATION")
    @Test fun periodicResourcesAndApkHaveSeparateNetworkConstraints() {
        val context = RuntimeEnvironment.getApplication()
        val resources = ReleaseBackgroundJob.jobInfo(context, ReleaseBackgroundJob.RESOURCE_JOB_ID)
        val apk = ReleaseBackgroundJob.jobInfo(context, ReleaseBackgroundJob.APK_JOB_ID)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, resources.networkType)
        assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, apk.networkType)
        for (job in listOf(resources, apk)) {
            assertTrue(job.isPeriodic)
            assertTrue(job.isPersisted)
            assertTrue(job.isRequireBatteryNotLow)
            assertTrue(job.isRequireStorageNotLow)
            assertEquals(TimeUnit.HOURS.toMillis(6), job.intervalMillis)
            assertEquals(TimeUnit.HOURS.toMillis(1), job.flexMillis)
        }
    }

    @Test fun schedulingTwiceKeepsOnlyOneJobOfEachKind() {
        val context = RuntimeEnvironment.getApplication()
        val scheduler = requireNotNull(context.getSystemService(JobScheduler::class.java))
        ReleaseBackgroundJob.schedule(context)
        ReleaseBackgroundJob.schedule(context)
        assertNotNull(scheduler.getPendingJob(ReleaseBackgroundJob.RESOURCE_JOB_ID))
        assertNotNull(scheduler.getPendingJob(ReleaseBackgroundJob.APK_JOB_ID))
        assertEquals(2, scheduler.allPendingJobs.count {
            it.id == ReleaseBackgroundJob.RESOURCE_JOB_ID || it.id == ReleaseBackgroundJob.APK_JOB_ID
        })
    }
}
