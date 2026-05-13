package com.guardian.app

import android.app.KeyguardManager
import android.app.Activity
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.*
import android.util.Log
import android.view.WindowManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class CaptureActivity : Activity() {

    private var cameraDevice: CameraDevice? = null
    private var imageReader: ImageReader? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Показываем поверх экрана блокировки
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        // Полностью прозрачное окно — невидимое для пользователя
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        setContentView(android.R.layout.activity_list_item)
        window.decorView.alpha = 0f

        val trigger = intent.getStringExtra("trigger") ?: "UNKNOWN"
        Log.d(TAG, "CaptureActivity запущена, триггер: $trigger")

        // Небольшая задержка чтобы окно успело показаться
        handler.postDelayed({ openFrontCamera(trigger) }, 500)
    }

    private fun openFrontCamera(trigger: String) {
        val manager = getSystemService(CAMERA_SERVICE) as CameraManager
        val frontId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
        } ?: run {
            Log.e(TAG, "Фронтальная камера не найдена")
            finish()
            return
        }

        try {
            manager.openCamera(frontId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    Log.d(TAG, "Камера открыта!")
                    cameraDevice = camera
                    capturePhoto(camera, trigger)
                }
                override fun onDisconnected(camera: CameraDevice) {
                    camera.close(); finish()
                }
                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Ошибка камеры: $error")
                    camera.close(); finish()
                }
            }, handler)
        } catch (e: SecurityException) {
            Log.e(TAG, "Нет разрешения: ${e.message}"); finish()
        }
    }

    private fun capturePhoto(camera: CameraDevice, trigger: String) {
        imageReader = ImageReader.newInstance(640, 480, android.graphics.ImageFormat.JPEG, 1)
        imageReader!!.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            val buffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
            image.close()
            savePhoto(bytes, trigger)
            camera.close()
            finish()
        }, handler)

        try {
            val surface = imageReader!!.surface
            camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(session: CameraCaptureSession) {
                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                        addTarget(surface)
                        set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                    }.build()
                    session.capture(req, null, handler)
                }
                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Log.e(TAG, "Сессия не настроена"); finish()
                }
            }, handler)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка: ${e.message}"); finish()
        }
    }

    private fun savePhoto(bytes: ByteArray, trigger: String) {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dir = File(filesDir, "captures").also { it.mkdirs() }
        val file = File(dir, "guardian_$ts.jpg")
        file.writeBytes(bytes)
        Log.d(TAG, "✅ Фото сохранено: ${file.absolutePath}")

        Thread {
            GuardianDatabase.getInstance(this).intruderDao().insert(
                IntruderRecord(photoPath = file.absolutePath, trigger = trigger,
                    timestamp = ts, latitude = null, longitude = null, riskLevel = "HIGH")
            )
        }.start()
    }

    override fun onDestroy() {
        cameraDevice?.close()
        imageReader?.close()
        super.onDestroy()
    }

    companion object { private const val TAG = "CaptureActivity" }
}
