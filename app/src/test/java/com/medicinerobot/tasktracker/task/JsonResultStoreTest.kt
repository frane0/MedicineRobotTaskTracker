package com.medicinerobot.tasktracker.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class JsonResultStoreTest {

    @Test
    fun save_doesNotOverwriteAnExistingResult() {
        val directory = Files.createTempDirectory("sonuclar").toFile()
        val store = JsonResultStore(directory)
        val first = result(details = "ilk karar")
        val file = store.save(first)
        store.save(first.copy(details = "elle geçti", passed = true, outcome = Outcome.PASS))
        val loaded = store.loadAll().single()
        assertEquals("ilk karar", loaded.result.details)
        assertFalse(loaded.result.passed)
        assertTrue(file.readText().contains("ilk karar"))
        assertFalse(file.readText().contains("elle geçti"))
    }

    @Test
    fun loadAll_skipsCorruptFiles() {
        val directory = Files.createTempDirectory("sonuclar").toFile()
        val store = JsonResultStore(directory)
        store.save(result(details = "sağlam"))
        java.io.File(directory, "bozuk.json").writeText("bu json değil")
        val loaded = store.loadAll()
        assertEquals(1, loaded.size)
        assertEquals("sağlam", loaded.single().result.details)
    }

    @Test
    fun save_roundTripsNullableBattery() {
        val directory = Files.createTempDirectory("sonuclar").toFile()
        val store = JsonResultStore(directory)
        store.save(result(details = "pil yok").copy(batteryStartPercent = null, batteryEndPercent = null))
        val loaded = store.loadAll().single().result
        assertEquals(null, loaded.batteryStartPercent)
        assertEquals(null, loaded.batteryEndPercent)
        assertEquals(TaskType.CHARGING, loaded.taskType)
    }

    private fun result(details: String) = TaskResult(
        taskType = TaskType.CHARGING,
        startedAtMillis = 1L,
        endedAtMillis = 2L,
        durationMillis = 1L,
        batteryStartPercent = 70,
        batteryEndPercent = 70,
        tiltMinDegrees = 0.5f,
        tiltMaxDegrees = 1.5f,
        tiltAverageDegrees = 1f,
        distanceMeters = 0f,
        direction = null,
        chargingSeen = false,
        passed = false,
        outcome = Outcome.FAIL_CHARGE,
        details = details,
    )
}
