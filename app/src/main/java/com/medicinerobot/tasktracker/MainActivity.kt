package com.medicinerobot.tasktracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.medicinerobot.tasktracker.robot.RobotViewModel
import com.medicinerobot.tasktracker.task.TaskViewModel
import com.medicinerobot.tasktracker.ui.RobotApp
import com.medicinerobot.tasktracker.ui.theme.MedicineRobotTaskTrackerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RobotViewModel by viewModels()
    private val taskViewModel: TaskViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            viewModel.onPermissionsResult(grants.isNotEmpty() && grants.values.all { it })
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MedicineRobotTaskTrackerTheme {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onHostResumed() }
                LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onHostStopped() }
                RobotApp(viewModel, taskViewModel, onConnect = ::requestConnection)
            }
        }
    }

    /**
     * Wi-Fi specifier için gereken izinleri istedikten sonra bağlan.
     * API 33+: NEARBY_WIFI_DEVICES; API 29-32: konum izinleri; API 24-28: izin gerekmez.
     */
    private fun requestConnection() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            if (Build.VERSION.SDK_INT in 29..32) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
        }
        if (needed.isEmpty()) {
            viewModel.onPermissionsResult(true)
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
