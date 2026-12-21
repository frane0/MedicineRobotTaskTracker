package com.medicinerobot.tasktracker.task

import android.content.Context
import org.json.JSONObject
import java.io.File

data class SavedResult(
    val file: File,
    val result: TaskResult,
    val video: File? = null,
)

/**
 * Görev sonucunu bir kez yazar. Aynı zaman damgasındaki dosya yeniden yazılmaz;
 * geçti/kaldı kararı sonradan değiştirilemez.
 */
class JsonResultStore(
    private val directory: File,
) {
    fun save(result: TaskResult): File {
        directory.mkdirs()
        val file = File(directory, "gorev_${result.endedAtMillis}.json")
        if (!file.exists()) {
            file.writeText(result.toJson())
        }
        return file
    }

    fun videoFile(startedAtMillis: Long): File {
        directory.mkdirs()
        return File(directory, "gorev_$startedAtMillis.mp4")
    }

    fun videoFor(result: TaskResult): File? {
        val file = videoFile(result.startedAtMillis)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    /** En yeni kayıt önce olacak şekilde sonuçları okur; bozuk dosyaları atlar. */
    fun loadAll(): List<SavedResult> {
        val files = directory.listFiles { candidate ->
            candidate.isFile && candidate.extension == "json"
        } ?: return emptyList()
        return files
            .sortedWith(compareByDescending { it.lastModified() })
            .mapNotNull { file ->
                val result = runCatching { parseTaskResult(file.readText()) }.getOrNull() ?: return@mapNotNull null
                SavedResult(file, result, videoFor(result))
            }
    }

    companion object {
        fun from(context: Context): JsonResultStore {
            return JsonResultStore(File(context.applicationContext.filesDir, "sonuclar"))
        }
    }
}

fun TaskResult.toJson(): String {
    val json = JSONObject()
    json.put("schemaVersion", schemaVersion)
    json.put("taskType", taskType.name)
    json.put("startedAtMillis", startedAtMillis)
    json.put("endedAtMillis", endedAtMillis)
    json.put("durationMillis", durationMillis)
    json.putNullable("batteryStartPercent", batteryStartPercent)
    json.putNullable("batteryEndPercent", batteryEndPercent)
    json.putNullable("tiltMinDegrees", tiltMinDegrees)
    json.putNullable("tiltMaxDegrees", tiltMaxDegrees)
    json.putNullable("tiltAverageDegrees", tiltAverageDegrees)
    json.put("distanceMeters", distanceMeters.toDouble())
    json.putNullable("direction", direction?.name)
    json.put("chargingSeen", chargingSeen)
    json.put("passed", passed)
    json.put("outcome", outcome.name)
    json.put("details", details)
    json.putNullable("lastXMeters", lastXMeters)
    json.putNullable("lastYMeters", lastYMeters)
    json.putNullable("dockedVisually", dockedVisually)
    json.putNullable("loadSecure", loadSecure)
    return json.toString(2)
}

fun parseTaskResult(text: String): TaskResult? = try {
    val json = JSONObject(text)
    TaskResult(
        schemaVersion = json.optInt("schemaVersion", 1),
        taskType = TaskType.valueOf(json.getString("taskType")),
        startedAtMillis = json.getLong("startedAtMillis"),
        endedAtMillis = json.getLong("endedAtMillis"),
        durationMillis = json.getLong("durationMillis"),
        batteryStartPercent = json.nullableInt("batteryStartPercent"),
        batteryEndPercent = json.nullableInt("batteryEndPercent"),
        tiltMinDegrees = json.nullableFloat("tiltMinDegrees"),
        tiltMaxDegrees = json.nullableFloat("tiltMaxDegrees"),
        tiltAverageDegrees = json.nullableFloat("tiltAverageDegrees"),
        distanceMeters = json.getDouble("distanceMeters").toFloat(),
        direction = json.nullableString("direction")?.let { TravelDirection.valueOf(it) },
        chargingSeen = json.optBoolean("chargingSeen"),
        passed = json.optBoolean("passed"),
        outcome = Outcome.valueOf(json.getString("outcome")),
        details = json.optString("details"),
        lastXMeters = json.nullableFloat("lastXMeters"),
        lastYMeters = json.nullableFloat("lastYMeters"),
        dockedVisually = json.nullableBoolean("dockedVisually"),
        loadSecure = json.nullableBoolean("loadSecure"),
    )
} catch (_: Exception) {
    null
}

private fun JSONObject.putNullable(key: String, value: Any?) {
    if (value == null) put(key, JSONObject.NULL) else put(key, value)
}

private fun JSONObject.nullableInt(key: String): Int? =
    if (!has(key) || isNull(key)) null else optInt(key)

private fun JSONObject.nullableFloat(key: String): Float? =
    if (!has(key) || isNull(key)) null else optDouble(key).toFloat()

private fun JSONObject.nullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.nullableBoolean(key: String): Boolean? =
    if (!has(key) || isNull(key)) null else optBoolean(key)
