package com.medicinerobot.tasktracker.vision

/**
 * Sahadaki AprilTag kimlikleri. Baskıda tag36h11 kullanılır.
 *
 * Robot ve istasyon 5 cm, zemin 10 cm, kutu 2,5 cm basılır.
 * Ölçü, siyah çerçevenin dış kenarıdır; etrafında beyaz marjin gerekir.
 */
object TagIds {
    const val ROBOT = 1
    const val FLOOR_FIRST = 10
    const val FLOOR_LAST = 13
    const val STATION = 20
    const val BOX = 30

    const val ROBOT_SIZE_METERS = 0.05f
    const val FLOOR_SIZE_METERS = 0.10f
    const val BOX_SIZE_METERS = 0.025f
    const val STATION_SIZE_METERS = 0.05f

    fun isFloor(id: Int): Boolean = id in FLOOR_FIRST..FLOOR_LAST

    fun sizeMeters(id: Int): Float = when {
        id == ROBOT -> ROBOT_SIZE_METERS
        isFloor(id) -> FLOOR_SIZE_METERS
        id == STATION -> STATION_SIZE_METERS
        id == BOX -> BOX_SIZE_METERS
        else -> ROBOT_SIZE_METERS
    }
}
