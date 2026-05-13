package com.guardian.app

import android.app.Activity
import android.app.Dialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var devicePolicyManager: DevicePolicyManager
    private lateinit var adminComponent: ComponentName

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var bottomNav: LinearLayout

    private var currentScreen = "home"

    private val bg = Color.rgb(8, 8, 13)
    private val card = Color.rgb(20, 20, 32)
    private val border = Color.rgb(34, 34, 48)
    private val red = Color.rgb(232, 73, 76)
    private val green = Color.rgb(29, 158, 117)
    private val blue = Color.rgb(55, 138, 221)
    private val yellow = Color.rgb(239, 159, 39)
    private val textMain = Color.WHITE
    private val textMuted = Color.rgb(125, 125, 135)
    private val textDim = Color.rgb(82, 82, 92)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        adminComponent = ComponentName(this, GuardianAdminReceiver::class.java)

        setupBars()
        buildBaseLayout()
        showHome()
    }

    override fun onResume() {
        super.onResume()
        when (currentScreen) {
            "home" -> showHome()
            "stats" -> showStats()
            "settings" -> showSettings()
        }
    }

    private fun setupBars() {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.statusBarColor = Color.rgb(203, 181, 255)
        window.navigationBarColor = bg

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
    }

    private fun buildBaseLayout() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val contentParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )

        bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(14))
            setBackgroundColor(Color.rgb(13, 13, 23))
        }

        root.addView(content, contentParams)
        root.addView(bottomNav)

        setContentView(root)
    }

    private fun showHome() {
        currentScreen = "home"
        content.removeAllViews()

        content.addView(header("🛡 Guardian", if (captureCount() > 0) "${captureCount()} фото" else "ON"))

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            setPadding(0, 0, 0, 0)
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(16))
        }

        body.addView(statsRow())

        if (captureCount() > 0) {
            body.addView(alertBanner("Последняя фиксация сохранена", "фото есть во внутренней папке приложения"))
        } else {
            body.addView(alertBanner("Защита активна", "пока нет сохранённых попыток"))
        }

        body.addView(sectionTitle("последние вторжения"))

        val captures = captureFiles()

        if (captures.isEmpty()) {
            body.addView(emptyState())
        } else {
            captures.take(8).forEachIndexed { index, file ->
                body.addView(intruderCard(index, file))
            }
        }

        scroll.addView(body)
        content.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        renderBottomNav()
    }

    private fun showStats() {
        currentScreen = "stats"
        content.removeAllViews()

        content.addView(header("Статистика", "7 дней"))

        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(16))
        }

        body.addView(bigStatCard())

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(12))
        }

        row.addView(smallStat("PIN", "чаще всего", yellow), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            rightMargin = dp(5)
        })

        row.addView(smallStat("01:00–04:00", "опасное время", blue), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            leftMargin = dp(5)
        })

        body.addView(row)

        body.addView(sectionTitle("типы попыток"))
        body.addView(statTypeRow("🔐", "PIN-код", "12 попыток", "52%", blue))
        body.addView(statTypeRow("👆", "Отпечаток", "8 попыток", "35%", red))
        body.addView(statTypeRow("▦", "Паттерн", "3 попытки", "13%", green))

        scroll.addView(body)
        content.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        renderBottomNav()
    }

    private fun showSettings() {
        currentScreen = "settings"
        content.removeAllViews()

        content.addView(header("Настройки", if (isProtectionActive()) "активно" else "выкл"))

        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(16))
        }

        body.addView(sectionTitle("защита"))
        body.addView(settingsGroup(
            settingRow("🛡", "Статус защиты", if (isProtectionActive()) "Device Admin активен" else "Device Admin выключен", if (isProtectionActive()) "ON" else "OFF", if (isProtectionActive()) green else red),
            settingActionRow(
                if (isProtectionActive()) "Деактивировать защиту" else "Активировать защиту",
                if (isProtectionActive()) "отключить Device Admin" else "включить Device Admin",
                if (isProtectionActive()) red else green
            ) {
                if (isProtectionActive()) deactivateProtection() else activateProtection()
            }
        ))

        body.addView(sectionTitle("фото"))
        body.addView(settingsGroup(
            settingRow("📷", "Снимать фото", "при неверной попытке разблокировки", "ON", green),
            settingRow("📁", "Папка хранения", "files/captures внутри приложения", "${captureCount()}", blue),
            settingRow("🧹", "Авто-удаление", "позже можно добавить очистку", "30d", textMuted)
        ))

        body.addView(sectionTitle("разрешения"))
        body.addView(settingsGroup(
            settingRow("🔐", "Администратор устройства", "ловит ACTION_PASSWORD_FAILED", if (isProtectionActive()) "OK" else "REQ", if (isProtectionActive()) green else yellow),
            settingActionRow("Открыть настройки безопасности", "если нужно вручную проверить права", blue) {
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            }
        ))

        scroll.addView(body)
        content.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        renderBottomNav()
    }

    private fun header(titleText: String, badgeText: String): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(10))
        }

        val title = TextView(this).apply {
            text = titleText
            setTextColor(textMain)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
        }

        val badge = TextView(this).apply {
            text = badgeText
            textSize = 11f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = rounded(red, dp(18))
        }

        wrap.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        wrap.addView(badge)

        return wrap
    }

    private fun statsRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(12))
        }

        row.addView(smallStat("${captureCount()}", "фото сделано", red), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            rightMargin = dp(5)
        })

        row.addView(smallStat(if (isProtectionActive()) "ON" else "OFF", "статус охраны", if (isProtectionActive()) green else red), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            leftMargin = dp(5)
            rightMargin = dp(5)
        })

        row.addView(smallStat("1", "камера", blue), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            leftMargin = dp(5)
        })

        return row
    }

    private fun smallStat(value: String, label: String, color: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
            background = cardBg()
        }

        val num = TextView(this).apply {
            text = value
            textSize = if (value.length > 5) 16f else 23f
            setTextColor(color)
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
            maxLines = 1
        }

        val lbl = TextView(this).apply {
            text = label
            textSize = 10f
            setTextColor(textDim)
            setPadding(0, dp(6), 0, 0)
            maxLines = 2
        }

        box.addView(num)
        box.addView(lbl)

        return box
    }

    private fun alertBanner(title: String, subtitle: String): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedStroke(Color.rgb(26, 8, 8), Color.rgb(58, 16, 16), dp(13))
        }

        val icon = TextView(this).apply {
            text = "⚠️"
            textSize = 21f
            includeFontPadding = false
        }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }

        val t = TextView(this).apply {
            text = title
            setTextColor(Color.rgb(220, 95, 95))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }

        val s = TextView(this).apply {
            text = subtitle
            setTextColor(Color.rgb(112, 72, 72))
            textSize = 10f
            setPadding(0, dp(2), 0, 0)
        }

        texts.addView(t)
        texts.addView(s)

        wrap.addView(icon)
        wrap.addView(texts)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(14)
        }

        wrap.layoutParams = params
        return wrap
    }

    private fun sectionTitle(text: String): View {
        return TextView(this).apply {
            this.text = text.uppercase(Locale.getDefault())
            textSize = 11f
            setTextColor(textDim)
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(6), 0, dp(8))
        }
    }

    private fun emptyState(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(36), dp(18), dp(36))
            background = cardBg()
        }

        val icon = TextView(this).apply {
            text = "📸"
            textSize = 36f
            gravity = Gravity.CENTER
        }

        val title = TextView(this).apply {
            text = "Пока нет снимков"
            setTextColor(textMain)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }

        val sub = TextView(this).apply {
            text = "После неверной попытки разблокировки здесь появится карточка события."
            setTextColor(textDim)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), 0)
        }

        box.addView(icon)
        box.addView(title)
        box.addView(sub)

        return box
    }

    private fun intruderCard(index: Int, file: File): View {
        val cardWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg()
            setPadding(0, 0, dp(10), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { showPhotoDialog(file) }
        }

        val thumbColor = when (index % 4) {
            0 -> Color.rgb(42, 32, 16)
            1 -> Color.rgb(15, 26, 31)
            2 -> Color.rgb(34, 18, 21)
            else -> Color.rgb(15, 31, 18)
        }

        val thumbIconColor = when (index % 4) {
            0 -> yellow
            1 -> blue
            2 -> red
            else -> green
        }

        val thumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(thumbColor, dp(14))

            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            if (bitmap != null) {
                setImageBitmap(bitmap)
            }
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(8), dp(10))
        }

        val title = TextView(this).apply {
            text = "Неверная попытка разблокировки"
            setTextColor(textMain)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }

        val time = TextView(this).apply {
            text = formatFileTime(file)
            setTextColor(textDim)
            textSize = 11f
            setPadding(0, dp(3), 0, 0)
        }

        val path = TextView(this).apply {
            text = "Фото сохранено · ${file.name}"
            setTextColor(Color.rgb(85, 92, 120))
            textSize = 10f
            maxLines = 1
            setPadding(0, dp(5), 0, 0)
        }

        val tags = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(7), 0, 0)
        }

        tags.addView(tag("Опасность", red))
        tags.addView(tag("Фото", blue), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            leftMargin = dp(5)
        })

        info.addView(title)
        info.addView(time)
        info.addView(path)
        info.addView(tags)

        val arrow = TextView(this).apply {
            text = "›"
            textSize = 28f
            setTextColor(Color.rgb(60, 60, 70))
            gravity = Gravity.CENTER
        }

        cardWrap.addView(thumb, LinearLayout.LayoutParams(dp(92), dp(104)))
        cardWrap.addView(info, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        cardWrap.addView(arrow, LinearLayout.LayoutParams(dp(20), LinearLayout.LayoutParams.MATCH_PARENT))

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(10)
        }

        cardWrap.layoutParams = params
        return cardWrap
    }


    private fun showPhotoDialog(file: File) {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)

        if (bitmap == null) {
            Toast.makeText(this, "Не удалось открыть фото", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(12), dp(12))
            setBackgroundColor(Color.rgb(8, 8, 13))
        }

        val title = TextView(this).apply {
            text = file.name
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }

        val close = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { dialog.dismiss() }
        }

        val image = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
        }

        topBar.addView(
            title,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        topBar.addView(
            close,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        root.addView(
            topBar,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        root.addView(
            image,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        dialog.setContentView(root)
        dialog.show()

        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))
    }

    private fun tag(text: String, color: Int): View {
        return TextView(this).apply {
            this.text = text
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(color)
            setPadding(dp(7), dp(3), dp(7), dp(3))
            background = rounded(adjustAlpha(color, 0.16f), dp(7))
        }
    }

    private fun bigStatCard(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }

        val count = TextView(this).apply {
            text = "${captureCount()}"
            setTextColor(red)
            textSize = 42f
            typeface = Typeface.DEFAULT_BOLD
            includeFontPadding = false
        }

        val label = TextView(this).apply {
            text = "сохранённых фото"
            setTextColor(textDim)
            textSize = 12f
            setPadding(0, dp(6), 0, dp(18))
        }

        val chart = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(0, dp(8), 0, 0)
        }

        val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val heights = listOf(24, 48, 34, 62, 30, 76, 96)

        days.forEachIndexed { i, day ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }

            val bar = View(this).apply {
                background = rounded(if (i == 6) red else Color.rgb(40, 40, 54), dp(5))
            }

            val dayText = TextView(this).apply {
                text = day
                textSize = 9f
                setTextColor(if (i == 6) red else textDim)
                gravity = Gravity.CENTER
                setPadding(0, dp(5), 0, 0)
            }

            col.addView(bar, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(heights[i])
            ))
            col.addView(dayText)

            chart.addView(col, LinearLayout.LayoutParams(0, dp(118), 1f).apply {
                leftMargin = dp(3)
                rightMargin = dp(3)
            })
        }

        box.addView(count)
        box.addView(label)
        box.addView(chart)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(12)
        }

        box.layoutParams = params
        return box
    }

    private fun statTypeRow(iconText: String, titleText: String, subtitle: String, percent: String, color: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = cardBg()
        }

        val icon = TextView(this).apply {
            text = iconText
            textSize = 20f
            gravity = Gravity.CENTER
            background = rounded(adjustAlpha(color, 0.16f), dp(9))
        }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        val t = TextView(this).apply {
            text = titleText
            setTextColor(textMain)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }

        val s = TextView(this).apply {
            text = subtitle
            setTextColor(textDim)
            textSize = 10f
            setPadding(0, dp(2), 0, 0)
        }

        val p = TextView(this).apply {
            text = percent
            setTextColor(textDim)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        }

        texts.addView(t)
        texts.addView(s)

        row.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)))
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(p)

        row.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(8)
        }

        return row
    }

    private fun settingsGroup(vararg rows: View): View {
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(0, dp(3), 0, dp(3))
        }

        rows.forEach { group.addView(it) }

        group.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(14)
        }

        return group
    }

    private fun settingRow(iconText: String, titleText: String, subtitle: String, value: String, valueColor: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        val icon = TextView(this).apply {
            text = iconText
            textSize = 18f
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(28, 28, 40), dp(9))
        }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        val t = TextView(this).apply {
            text = titleText
            setTextColor(textMain)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }

        val s = TextView(this).apply {
            text = subtitle
            setTextColor(textDim)
            textSize = 10f
            setPadding(0, dp(2), 0, 0)
        }

        val v = TextView(this).apply {
            text = value
            setTextColor(valueColor)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = rounded(adjustAlpha(valueColor, 0.14f), dp(9))
        }

        texts.addView(t)
        texts.addView(s)

        row.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)))
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(v)

        return row
    }

    private fun settingActionRow(titleText: String, subtitle: String, color: Int, action: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { action() }
        }

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val t = TextView(this).apply {
            text = titleText
            setTextColor(color)
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
        }

        val s = TextView(this).apply {
            text = subtitle
            setTextColor(textDim)
            textSize = 10f
            setPadding(0, dp(2), 0, 0)
        }

        val arrow = TextView(this).apply {
            text = "›"
            setTextColor(color)
            textSize = 26f
            gravity = Gravity.CENTER
        }

        texts.addView(t)
        texts.addView(s)

        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(arrow, LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT))

        return row
    }

    private fun renderBottomNav() {
        bottomNav.removeAllViews()

        bottomNav.addView(navButton("🛡", "главная", currentScreen == "home") { showHome() })
        bottomNav.addView(navButton("📊", "статистика", currentScreen == "stats") { showStats() })
        bottomNav.addView(navButton("⚙️", "настройки", currentScreen == "settings") { showSettings() })
    }

    private fun navButton(icon: String, label: String, active: Boolean, onClick: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, dp(3))
            setOnClickListener { onClick() }
        }

        val i = TextView(this).apply {
            text = icon
            textSize = 20f
            gravity = Gravity.CENTER
            includeFontPadding = false
        }

        val l = TextView(this).apply {
            text = label
            textSize = 9f
            setTextColor(if (active) red else Color.rgb(80, 80, 90))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }

        box.addView(i)
        box.addView(l)

        return box.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
    }

    private fun isProtectionActive(): Boolean {
        return devicePolicyManager.isAdminActive(adminComponent)
    }

    private fun activateProtection() {
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Guardian использует права администратора устройства для фиксации неверных попыток разблокировки."
            )
        }
        startActivity(intent)
    }

    private fun deactivateProtection() {
        try {
            if (isProtectionActive()) {
                devicePolicyManager.removeActiveAdmin(adminComponent)
                Toast.makeText(this, "Защита деактивирована", Toast.LENGTH_SHORT).show()
            }
            showSettings()
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось деактивировать защиту", Toast.LENGTH_SHORT).show()
            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
    }

    private fun captureDir(): File {
        return File(filesDir, "captures")
    }

    private fun captureFiles(): List<File> {
        val dir = captureDir()
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase(Locale.getDefault()) in listOf("jpg", "jpeg", "png") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    private fun captureCount(): Int {
        return captureFiles().size
    }

    private fun formatFileTime(file: File): String {
        val sdf = SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.getDefault())
        return sdf.format(Date(file.lastModified()))
    }

    private fun cardBg(): GradientDrawable {
        return roundedStroke(card, border, dp(14))
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius.toFloat()
            setColor(color)
        }
    }

    private fun roundedStroke(color: Int, strokeColor: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius.toFloat()
            setColor(color)
            setStroke(dp(1), strokeColor)
        }
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = Math.round(Color.alpha(color) * factor)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
