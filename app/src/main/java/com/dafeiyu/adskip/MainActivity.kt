package com.dafeiyu.adskip

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("adskip", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var statusView: TextView
    private lateinit var enableBtn: Button
    private lateinit var switchView: Switch
    private lateinit var windowLabel: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var logView: TextView

    private val refreshRunnable = object : Runnable {
        override fun run() {
            refreshUi()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())

        enableBtn.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        switchView.isChecked = prefs.getBoolean("enabled", true)
        switchView.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("enabled", checked).apply()
        }

        val sec = prefs.getInt("window_sec", 6)
        windowLabel.text = windowText(sec)
        seekBar.progress = sec - 1
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val v = progress + 1
                windowLabel.text = windowText(v)
                prefs.edit().putInt("window_sec", v).apply()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        handler.post(refreshRunnable)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshRunnable)
        super.onDestroy()
    }

    private fun windowText(sec: Int) = "生效窗口：应用启动后 ${sec} 秒内自动找「跳过」"

    private fun refreshUi() {
        val on = isAccessibilityEnabled()
        if (on) {
            statusView.text = "无障碍服务：已开启 ✓"
            statusView.setTextColor(0xFF2E7D32.toInt())
            enableBtn.text = "已开启（点此进入无障碍设置）"
        } else {
            statusView.text = "无障碍服务：未开启 ✗ 请点下面按钮开启"
            statusView.setTextColor(0xFFC62828.toInt())
            enableBtn.text = "去开启无障碍服务"
        }

        val lines = AdSkipService.recentLogs()
        logView.text = if (lines.isEmpty()) {
            "（暂无记录：打开一个带开屏广告的 App 试试）"
        } else {
            lines.asReversed().joinToString("\n")
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getInt(contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        val services = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        if (enabled != 1 || services.isNullOrEmpty()) return false

        val expected = ComponentName(this, AdSkipService::class.java).flattenToString()
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(services)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    private fun buildUi(): View {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density + 0.5f).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "鲸鲸 · 开屏跳过"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFF1B3A6B.toInt())
        }
        root.addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val desc = TextView(this).apply {
            text = getString(R.string.home_desc)
            textSize = 14f
            setTextColor(0xFF555555.toInt())
            setLineSpacing(0f, 1.25f)
        }
        root.addView(desc, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        statusView = TextView(this).apply { textSize = 15f }
        root.addView(statusView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })

        enableBtn = Button(this)
        root.addView(enableBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        switchView = Switch(this).apply { text = "总开关：自动跳过"; textSize = 15f }
        root.addView(switchView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })

        windowLabel = TextView(this).apply { textSize = 15f; setTextColor(0xFF333333.toInt()) }
        root.addView(windowLabel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })

        seekBar = SeekBar(this).apply { max = 9 }
        root.addView(seekBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val logTitle = TextView(this).apply {
            text = "最近动作（最多 40 条）"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(0xFF333333.toInt())
        }
        root.addView(logTitle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) })

        logView = TextView(this).apply {
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(0xFF444444.toInt())
        }
        root.addView(logView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })

        return ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }
    }
}
