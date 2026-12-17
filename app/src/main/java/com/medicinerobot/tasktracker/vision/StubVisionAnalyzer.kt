package com.medicinerobot.tasktracker.vision

import com.medicinerobot.tasktracker.task.Movement
import com.medicinerobot.tasktracker.task.MovementAnalysis

/**
 * Kamera karesini okumaz. Yer değiştirme üretmez; görev bu yüzden kendiliğinden geçmez.
 * Gerçek görüntü işleme bağlanınca [com.medicinerobot.tasktracker.task.TaskViewModel]
 * içindeki örnek bu sınıfın yerine konur.
 */
class StubVisionAnalyzer : VisionAnalyzer {
    override fun analyze(frame: VisionFrame): MovementAnalysis {
        return MovementAnalysis(
            movement = Movement.UNMEASURED,
            direction = null,
            confidence = 0f,
            loadSecure = null,
            displacementMeters = 0f,
            measured = false,
        )
    }
}
