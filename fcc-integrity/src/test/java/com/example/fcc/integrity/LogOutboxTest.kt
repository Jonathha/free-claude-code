package com.example.fcc.integrity

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

class LogOutboxTest {
    @get:Rule val tmp = TemporaryFolder()
    private val start = 1_800_000_000_000L
    private fun events(count: Int) = List(count) { LogEvent(start + it, "INFO", "App", "main") }

    @Test fun burstWhileDiskIsBusyIsBoundedAndPrefersErrors() {
        val executor = ScheduledThreadPoolExecutor(1)
        val gate = CountDownLatch(1)
        val busy = CountDownLatch(1)
        val writer = LogWriter(LogOutbox(tmp.root), executor)
        try {
            executor.execute { busy.countDown(); gate.await() }
            assertTrue(busy.await(5, TimeUnit.SECONDS))
            repeat(10000) { writer.offer("INFO", "App", "main") }
            writer.offer("ERROR", "Update", "invalid")
            writer.offer("ERROR", "App", "untrusted message")
            assertEquals(1, executor.queue.size)
            gate.countDown()
            executor.shutdown()
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS))
            val records = tmp.root.listFiles()!!.filter { it.extension == "log" }.flatMap { it.readLines() }
            assertEquals(256, records.size)
            assertEquals(1, records.count { it.contains("|ERROR|Update|invalid") })
            assertTrue(records.none { it.contains("untrusted") })
        } finally {
            gate.countDown()
            executor.shutdownNow()
        }
    }

    @Test fun moreThan100SpreadAcrossHeartbeatsAndRestarts() {
        LogOutbox(tmp.root).append(events(121), start)
        assertNull(LogOutbox(tmp.root).due(start + 299999))
        val received = mutableListOf<StoredEvent>()
        for (i in 0..6) {
            val outbox = LogOutbox(tmp.root)
            val time = start + 300000 + i * 60000
            val shipment = requireNotNull(outbox.due(time))
            assertEquals(if (i < 6) 20 else 1, shipment.entries.size)
            received.addAll(shipment.entries)
            outbox.acknowledge(shipment, shipment.entries.last().uid)
            assertNull(LogOutbox(tmp.root).due(time + 59999))
        }
        assertEquals(events(121), received.map { it.event })
        assertEquals(121, received.map { it.uid }.toSet().size)
        assertNull(LogOutbox(tmp.root).due(start + 900000))
    }

    @Test fun noAckOrWrongAckRetriesSameIdsWithoutLosingConcurrentArrivals() {
        val outbox = LogOutbox(tmp.root)
        outbox.append(events(3), start)
        val first = requireNotNull(outbox.due(start + 300000))
        outbox.append(events(5), start + 310000)
        outbox.acknowledge(first, "wrong")
        val retry = requireNotNull(LogOutbox(tmp.root).due(start + 360000))
        assertEquals(first, retry)
        outbox.acknowledge(retry, retry.entries.last().uid)
        assertEquals(5, outbox.due(start + 420000)?.entries?.size)
    }

    @Test fun diskBoundWithInflightBatchAndExpiredEntries() {
        val outbox = LogOutbox(tmp.root)
        outbox.append(events(20), start)
        val inflight = requireNotNull(outbox.due(start + 300000))
        outbox.append(events(4000), start + 301000)
        assertEquals(49, tmp.root.listFiles()!!.count { it.extension == "log" })
        assertEquals(inflight, outbox.due(start + 360000))
        assertNull(outbox.due(start + 8 * 86400000L))
        assertEquals(listOf("attempt"), tmp.root.list()!!.toList())
    }

    @Test fun sustainedRotationCannotPostponeDeliveryAndClearRemovesPending() {
        val outbox = LogOutbox(tmp.root)
        outbox.append(events(2), start)
        outbox.append(events(1100).map { it.copy(at = it.at + 240000) }, start + 240000)
        assertNull(outbox.due(start + 299999))
        assertEquals(20, outbox.due(start + 300000)?.entries?.size)
        assertTrue(outbox.clear())
        assertNull(outbox.due(start + 900000))
    }

    @Test fun newWindowWaitsFiveMinutesAfterQueueIsEmpty() {
        val outbox = LogOutbox(tmp.root)
        outbox.append(events(1), start)
        val first = requireNotNull(outbox.due(start + 300000))
        outbox.acknowledge(first, first.entries.last().uid)
        outbox.append(listOf(LogEvent(start + 330000, "INFO", "App", "worker")), start + 330000)
        assertNull(outbox.due(start + 629999))
        assertNotNull(outbox.due(start + 630000))
    }

    @Test fun damagedSegmentDoesNotPoisonLaterBatches() {
        val outbox = LogOutbox(tmp.root)
        outbox.append(events(21), start)
        File(tmp.root, "0000000000000000001.log").writeText("truncated|line")
        assertEquals(1, outbox.due(start + 300020)?.entries?.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun noArbitraryText() {
        LogEvent(start, "ERROR", "App", "not a category")
    }
}
