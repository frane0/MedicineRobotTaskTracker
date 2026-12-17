package com.medicinerobot.tasktracker.ui

import android.content.Intent
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.medicinerobot.tasktracker.robot.RobotViewModel

/** Web arayüzündeki dışa aktarımın karşılığı: JSON'u paylaşım sayfasıyla verir. */
@Composable
fun BackupButton(viewModel: RobotViewModel, enabled: Boolean) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            val json = viewModel.backupJson() ?: return@OutlinedButton
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "robot_kalibrasyon_yedegi.json")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            context.startActivity(
                Intent.createChooser(intent, "Kalibrasyon ve ayar yedeğini paylaş")
            )
        },
        enabled = enabled,
    ) {
        Text("Kalibrasyon ve ayar yedeğini indir")
    }
}
