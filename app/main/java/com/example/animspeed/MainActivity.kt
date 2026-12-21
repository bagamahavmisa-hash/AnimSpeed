package com.example.animspeed

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private val keys = listOf(
        Settings.Global.WINDOW_ANIMATION_SCALE to "Анимация окон",
        Settings.Global.TRANSITION_ANIMATION_SCALE to "Анимация переходов",
        Settings.Global.ANIMATOR_DURATION_SCALE to "Длительность анимаций"
    )
    private val bars = mutableListOf<SeekBar>()

    private val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) grant()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 120)
        }
        button(root, "Выдать доступ через Shizuku") { requestAccess() }
        keys.forEach { (key, name) ->
            val label = TextView(this).apply { textSize = 18f; setPadding(0, 40, 0, 8) }
            // Шаг 0.05, диапазон 0..2x
            val bar = SeekBar(this).apply { max = 40 }
            fun show(p: Int) { label.text = "$name: %.2fx".format(p / 20f) }
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) = show(p)
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
            val value = Settings.Global.getFloat(contentResolver, key, 1f)
            bar.progress = (value * 20).toInt()
            show(bar.progress)
            bars.add(bar)
            root.addView(label)
            root.addView(bar)
        }
        button(root, "Применить") { apply() }
        button(root, "Быстро (0.5x)") { preset(10) }
        button(root, "Плавно (1.5x)") { preset(30) }
        button(root, "Выключить анимации") { preset(0) }
        button(root, "Сброс (1x)") { preset(20) }
        setContentView(ScrollView(this).apply { addView(root) })
        Shizuku.addRequestPermissionResultListener(listener)
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(listener)
        super.onDestroy()
    }

    private fun button(parent: LinearLayout, title: String, action: () -> Unit) {
        parent.addView(Button(this).apply { text = title; setOnClickListener { action() } })
    }

    private fun preset(progress: Int) {
        bars.forEach { it.progress = progress }
        apply()
    }

    private fun apply() {
        try {
            keys.forEachIndexed { i, (key, _) ->
                Settings.Global.putFloat(contentResolver, key, bars[i].progress / 20f)
            }
            toast("Готово")
        } catch (e: SecurityException) {
            toast("Нет доступа: сначала выдайте его")
        }
    }

    private fun requestAccess() {
        if (!Shizuku.pingBinder()) return toast("Запустите Shizuku")
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) grant()
        else Shizuku.requestPermission(1)
    }

    private fun grant() {
        try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java,
                Array<String>::class.java, String::class.java
            )
            method.isAccessible = true
            val command = arrayOf("pm", "grant", packageName,
                "android.permission.WRITE_SECURE_SETTINGS")
            val process = method.invoke(null, command, null, null) as Process
            toast(if (process.waitFor() == 0) "Доступ выдан"
                  else "Ошибка: включите отладку по USB (настройки безопасности)")
        } catch (e: Exception) {
            toast("Ошибка: ${e.message}")
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
