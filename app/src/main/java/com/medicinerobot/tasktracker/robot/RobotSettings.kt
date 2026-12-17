package com.medicinerobot.tasktracker.robot

import org.json.JSONObject

/** GET /api/settings içindeki tek kontrol parametresi. */
data class RobotParam(
    val key: String,
    val label: String,
    val group: String,
    val unit: String,
    val hint: String,
    val original: Double,
    val value: Double,
    val min: Double,
    val max: Double,
    val step: Double,
    val kind: Int,
) {
    val isToggle: Boolean get() = kind == 2
    val isInteger: Boolean get() = kind == 1
}

/**
 * /api/settings yanıtı: şema imzası, revizyon, meşgul bayrağı ve parametre listesi.
 * rawJson, kalibrasyon yedeği dışa aktarımında web arayüzüyle aynı biçimde kullanılır.
 */
data class RobotSettings(
    val schema: Long,
    val revision: Long,
    val busy: Boolean,
    val params: List<RobotParam>,
    val rawJson: String,
) {
    val groups: List<String> get() = params.map { it.group }.distinct()

    fun param(key: String): RobotParam? = params.firstOrNull { it.key == key }

    companion object {
        fun parse(text: String): RobotSettings? = try {
            val o = JSONObject(text)
            val array = o.getJSONArray("params")
            val params = (0 until array.length()).map { i ->
                val p = array.getJSONObject(i)
                RobotParam(
                    key = p.getString("key"),
                    label = p.getString("label"),
                    group = p.getString("group"),
                    unit = p.optString("unit"),
                    hint = p.optString("hint"),
                    original = p.getDouble("original"),
                    value = p.getDouble("value"),
                    min = p.getDouble("min"),
                    max = p.getDouble("max"),
                    step = p.getDouble("step"),
                    kind = p.optInt("kind"),
                )
            }
            RobotSettings(
                schema = o.getLong("schema"),
                revision = o.getLong("revision"),
                busy = o.optBoolean("busy"),
                params = params,
                rawJson = text,
            )
        } catch (_: Exception) {
            null
        }
    }
}
