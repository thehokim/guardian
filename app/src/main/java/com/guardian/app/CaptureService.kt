package com.guardian.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.*
import android.util.Log
import android.view.Surface
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class CaptureService : Service() {

    private var cameraManager: CameraManager? = null
    private var cameraDevice: CameraDevice? = null
    private var imageReader: ImageReader? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        startForeground(1001, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val trigger = intent?.getStringExtra(EXTRA_TRIGGER) ?: TRIGGER_PASSWORD_FAIL
        openFrontCamera(trigger)
        return START_NOT_STICKY
    }

    private fun openFrontCamera(trigger: String) {
        try {
            val frontCameraId = getFrontCameraId() ?: run {
                Log.e(TAG, "Фронтальная камера не найдена")
                stopSelf()
                return
            }

            cameraManager?.openCamera(frontCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    takePicture(camera, trigger)
                }
                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    stopSelf()
                }
                override fun onError(camera: CameraDevice, error: Int) {
                    Log.e(TAG, "Ошибка камеры: $error")
                    camera.close()
                    stopSelf()
                }
            }, handler)

        } catch (e: SecurityException) {
            Log.e(TAG, "Нет разрешения на камеру: ${e.message}")
            stopSelf()
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка: ${e.message}")
            stopSelf()
        }
    }

    private fun takePicture(camera: CameraDevice, trigger: String) {
        imageReader = ImageReader.newInstance(640, 480, android.graphics.ImageFormat.JPEG, 1)

        imageReader?.setOnImageAvailableListener({ reader ->
            val image = reader.acquireLatestImage()
            image?.let {
                val buffer = it.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                it.close()
                savePhoto(bytes, trigger)
            }
            camera.close()
            stopSelf()
        }, handler)

        try {
            val surface = imageReader!!.surface
            camera.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                            addTarget(surface)
                            set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        }.build()
                        session.capture(request, null, handler)
                    }
                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "Не удалось настроить сессию камеры")
                        camera.close()
                        stopSelf()
                    }
                },
                handler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка сессии: ${e.message}")
            camera.close()
            stopSelf()
        }
    }

    private fun getFrontCameraId(): String? {
        cameraManager?.cameraIdList?.forEach { id ->
            val chars = cameraManager?.getCameraCharacteristics(id)
            val facing = chars?.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_FRONT) return id
        }
        return null
    }

    private fun savePhoto(bytes: ByteArray, trigger: String) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dir = File(filesDir, "captures").also { it.mkdirs() }
        val file = File(dir, "guardian_$timestamp.jpg")
        file.writeBytes(bytes)
        Log.d(TAG, "✅ Фото сохранено: ${file.absolutePath}")

        // Сохраняем в БД
        Thread {
            val db = GuardianDatabase.getInstance(this)
            db.intruderDao().insert(
                IntruderRecord(
                    photoPath = file.absolutePath,
                    trigger = trigger,
                    timestamp = timestamp,
                    latitude = null,
                    longitude = null,
                    riskLevel = "MEDIUM"
                )
            )
        }.start()
    }

    private fun buildNotification(): Notification {
        val channelId = "guardian_bg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "Guardian", NotificationManager.IMPORTANCE_MIN)
            ch.setSound(null, null)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        return Notification.Builder(this, channelId)
            .setContentTitle("Защита")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .build()
    }

    override fun onDestroy() {
        cameraDevice?.close()
        imageReader?.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    companion object {
        private const val TAG = "CaptureService"
        const val EXTRA_TRIGGER = "trigger"
        const val TRIGGER_PASSWORD_FAIL = "PASSWORD_FAIL"
    }
}
