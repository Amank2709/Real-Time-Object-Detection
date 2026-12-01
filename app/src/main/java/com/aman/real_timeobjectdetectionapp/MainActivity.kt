package com.aman.real_timeobjectdetectionapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.aman.real_timeobjectdetectionapp.camera.CameraController
import com.aman.real_timeobjectdetectionapp.ui.OverlayView
import android.widget.Toast
import android.widget.CheckBox

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var overlayView: OverlayView
    private var cameraController: CameraController? = null
    private lateinit var detectionSwitch: CheckBox

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                onCameraPermissionGranted()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        overlayView = findViewById(R.id.overlayView)

        detectionSwitch = findViewById(R.id.detectionSwitch)
        detectionSwitch.setOnCheckedChangeListener { _, checked ->
            cameraController?.setDetectionEnabled(checked)
        }
        checkCameraPermission()
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            onCameraPermissionGranted()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun onCameraPermissionGranted() {

        cameraController = CameraController(
            context = this,
            previewView = previewView,
            lifecycleOwner = this,
            overlayView = overlayView,
            onDetectionError = {
                detectionSwitch.isChecked = false
                Toast.makeText(this, R.string.detection_error, Toast.LENGTH_LONG).show()
            }
        )

        cameraController?.setDetectionEnabled(detectionSwitch.isChecked)
        cameraController?.startCamera()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraController?.close()
    }
}
