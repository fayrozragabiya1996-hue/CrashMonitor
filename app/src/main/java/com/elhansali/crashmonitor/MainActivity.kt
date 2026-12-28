
package com.elhansali.crashmonitor

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val captureRequest = 501
    private val prefs by lazy {
        getSharedPreferences("monitor", Context.MODE_PRIVATE)
    }

    private lateinit var status: TextView
    private lateinit var summary: TextView
    private lateinit var lastResult: TextView

    private var showingMain = true

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77
            )
        }

        showMainPage()
    }

    private fun showMainPage() {
        showingMain = true

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(20), dp(24), dp(20), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "مراقب Crash"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setPadding(0, 0, 0, dp(12))
        }

        val info = TextView(this).apply {
            text = "اعرض لعبة Crash وابدأ المراقبة. يقرأ التطبيق المضاعف من منطقة الرسم بعد ثباته، ويسجل كل نتيجة مرة واحدة. هذه أداة لتسجيل النتائج السابقة وليست للتنبؤ."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(16))
        }

        status = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(8))
        }

        summary = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setPadding(0, dp(10), 0, dp(10))
        }

        lastResult = TextView(this).apply {
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setPadding(0, dp(6), 0, dp(12))
        }

        val start = Button(this).apply {
            text = "بدء المراقبة التلقائية"
            setOnClickListener {
                val manager =
                    getSystemService(MEDIA_PROJECTION_SERVICE)
                            as MediaProjectionManager

                @Suppress("DEPRECATION")
                startActivityForResult(
                    manager.createScreenCaptureIntent(),
                    captureRequest
                )
            }
        }

        val stop = Button(this).apply {
            text = "إيقاف المراقبة"
            setOnClickListener {
                startService(
                    Intent(
                        this@MainActivity,
                        ScreenMonitorService::class.java
                    ).setAction(ScreenMonitorService.ACTION_STOP)
                )
                Toast.makeText(
                    this@MainActivity,
                    "تم طلب إيقاف المراقبة",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val reset = Button(this).apply {
            text = "تصفير العداد ومسح السجل"
            setOnClickListener {
                prefs.edit()
                    .putInt("streak", 0)
                    .putString("history", "")
                    .putString("all_results", "")
                    .putString("last_result", "—")
                    .putString(
                        "status",
                        "تم تصفير العداد ومسح السجلات الثلاثة يدوياً"
                    )
                    .apply()

                refresh()
            }
        }

        content.addView(title)
        content.addView(info)
        content.addView(status)
        content.addView(summary)
        content.addView(lastResult)
        content.addView(start)
        content.addView(stop)
        content.addView(reset)

        val entries = getEntries()

        val recent = entries.takeLast(50).reversed()
        val previous = entries.dropLast(50).takeLast(50).reversed()
        val oldest = entries.dropLast(100).takeLast(50).reversed()

        content.addView(
            createLogButton(
                "السجل الأول",
                "أحدث 50 نتيجة",
                recent
            )
        )

        content.addView(
            createLogButton(
                "السجل الثاني",
                "الـ50 نتيجة السابقة",
                previous
            )
        )

        content.addView(
            createLogButton(
                "السجل الثالث",
                "أقدم 50 نتيجة",
                oldest
            )
        )

        val page = ScrollView(this).apply {
            addView(content)
        }

        setContentView(page)
        refresh()
    }

    private fun createLogButton(
        title: String,
        description: String,
        values: List<String>
    ): View {

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))

            background = GradientDrawable().apply {
                setColor(Color.rgb(242, 245, 249))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.LTGRAY)
            }

            setOnClickListener {
                showLogPage(title, values)
            }
        }

        val heading = TextView(this).apply {
            text = title
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setTypeface(null, Typeface.BOLD)
        }

        val detail = TextView(this).apply {
            text = "$description  |  ${values.size} نتيجة\nاضغط لعرض السجل بالكامل"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(5), 0, 0)
        }

        container.addView(heading)
        container.addView(detail)

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, dp(8), 0, dp(8))

        container.layoutParams = params
        return container
    }

    private fun showLogPage(title: String, values: List<String>) {
        showingMain = false

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(dp(12), dp(20), dp(12), dp(20))
            setBackgroundColor(Color.WHITE)
        }

        val heading = TextView(this).apply {
            text = "$title\n${values.size} نتيجة"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(16))
        }

        val back = Button(this).apply {
            text = "العودة إلى السجلات الثلاثة"
            setOnClickListener {
                showMainPage()
            }
        }

        content.addView(heading)
        content.addView(back)

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(12), 0, dp(12))
        }

        if (values.isEmpty()) {
            val empty = TextView(this).apply {
                text = "لا توجد نتائج مسجلة في هذا السجل بعد"
                textSize = 17f
                gravity = Gravity.CENTER
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(30), 0, dp(30))
            }
            grid.addView(empty)
        } else {
            values.chunked(5).forEach { rowValues ->

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    gravity = Gravity.CENTER
                }

                rowValues.forEach { value ->
                    val cell = TextView(this).apply {
                        text = value
                        textSize = 15f
                        gravity = Gravity.CENTER
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(resultColor(value))
                        setPadding(dp(2), dp(12), dp(2), dp(12))
                        background = GradientDrawable().apply {
                            setColor(Color.rgb(247, 248, 250))
                            cornerRadius = dp(7).toFloat()
                            setStroke(dp(1), Color.LTGRAY)
                        }
                    }

                    val params = LinearLayout.LayoutParams(
                        0,
                        dp(55),
                        1f
                    )
                    params.setMargins(dp(2), dp(3), dp(2), dp(3))
                    row.addView(cell, params)
                }

                repeat(5 - rowValues.size) {
                    val blank = View(this)
                    val params = LinearLayout.LayoutParams(
                        0,
                        dp(55),
                        1f
                    )
                    params.setMargins(dp(2), dp(3), dp(2), dp(3))
                    row.addView(blank, params)
                }

                grid.addView(
                    row,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }

        content.addView(
            grid,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val page = ScrollView(this).apply {
            addView(content)
        }

        setContentView(page)
    }

    private fun getEntries(): List<String> {
        return prefs.getString("all_results", "")
            .orEmpty()
            .split('|')
            .filter { it.isNotBlank() }
            .takeLast(150)
    }

    private fun resultColor(value: String): Int {
        val number = value
            .removeSuffix("x")
            .removeSuffix("X")
            .toDoubleOrNull()

        return when {
            number == null -> Color.DKGRAY
            number < 2.0 -> Color.rgb(220, 38, 38)
            number > 10.0 -> Color.rgb(37, 99, 235)
            else -> Color.rgb(22, 163, 74)
        }
    }

    @Deprecated("Deprecated by Android, retained for broad device compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == captureRequest) {
            if (resultCode == RESULT_OK && data != null) {

                val service = Intent(
                    this,
                    ScreenMonitorService::class.java
                ).apply {
                    action = ScreenMonitorService.ACTION_START
                    putExtra(
                        ScreenMonitorService.EXTRA_RESULT_CODE,
                        resultCode
                    )
                    putExtra(
                        ScreenMonitorService.EXTRA_DATA,
                        data
                    )
                }

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(service)
                } else {
                    startService(service)
                }

                status.text =
                    "تم بدء جلسة المراقبة. ارجع إلى صفحة اللعبة."

            } else {
                Toast.makeText(
                    this,
                    "لم تتم الموافقة على التقاط الشاشة",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (showingMain) refresh()
    }

    private fun refresh() {
        if (!::status.isInitialized) return

        status.text = prefs.getString(
            "status",
            "الحالة: في انتظار بدء المراقبة"
        )

        val streak = prefs.getInt("streak", 0)
        summary.text = "الخسائر المتتالية: $streak / 10"

        lastResult.text =
            "آخر نتيجة مقروءة: ${prefs.getString("last_result", "—")}"
    }
}
