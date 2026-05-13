package com.guardian.app

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class GuardianAdminReceiver : DeviceAdminReceiver() {

    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        Log.d(TAG, "Неверная попытка разблокировки зафиксирована")

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_FAIL_COUNT, 0) + 1
        prefs.edit().putInt(KEY_FAIL_COUNT, count).apply()

        if (count >= prefs.getInt(KEY_THRESHOLD, 1)) {
            prefs.edit().putInt(KEY_FAIL_COUNT, 0).apply()

            // Запускаем Activity поверх экрана блокировки
            val captureIntent = Intent(context, CaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                putExtra("trigger", "PASSWORD_FAIL")
            }
            context.startActivity(captureIntent)
        }
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        super.onPasswordSucceeded(context, intent)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_FAIL_COUNT, 0).apply()
    }

    companion object {
        private const val TAG = "GuardianAdmin"
        const val PREFS_NAME = "guardian_prefs"
        const val KEY_FAIL_COUNT = "fail_count"
        const val KEY_THRESHOLD = "threshold"
    }
}
