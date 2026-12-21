package com.example.animspeed

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private val keys = listOf(
        Settings.Global.WINDOW_ANIMATION_SCALE to "Анимация окон",
        Settings.Global.TRANSITION_ANIMATION_SCALE to "Анимация переходов",
        Settings.Global.ANIMATOR_DURATION_SCALE to "Общая длительность"
    )
    private val bars = mutableListOf<SeekBar>()

    private val baseDurationMs = 320L
    private lateinit var previewBox: View
    private var currentAnim: AnimatorSet? = null
    private var autoRepeat = false
    private var lastTest: String? = null

    private val listener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) grant()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(R.style.AppTheme)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.bg))
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }

        root.addView(header())
        root.addView(card { card ->
            card.addView(textButton("Выдать доступ через Shizuku", primary = true) { requestAccess() })
        })

        root.addView(sectionTitle("Живое превью"))
        root.addView(card { it.addView(buildPreviewBlock()) })

        root.addView(sectionTitle("Параметры анимаций"))
        root.addView(card { card ->
            keys.forEachIndexed { index, pair ->
                val (key, name) = pair
                val label = TextView(this).apply {
                    setTextAppearanceCompat(R.style.CardLabel)
                }
                val bar = SeekBar(this).apply { max = 40 }
                fun show(p: Int) { label.text = "$name  ·  %.2fx".format(p / 20f) }
                bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                        show(p)
                        if (user) replayIfActive()
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {}
                })
                val value = Settings.Global.getFloat(contentResolver, key, 1f)
                bar.progress = (value * 20).toInt()
                show(bar.progress)
                bars.add(bar)
                card.addView(label)
                card.addView(bar)
                if (index != keys.lastIndex) card.addView(divider())
            }
        })

        root.addView(card { card ->
            card.addView(textButton("Применить", primary = true) { apply() })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(secondaryInRow("Быстро 0.5x") { preset(10) })
            row.addView(secondaryInRow("Плавно 1.5x") { preset(30) })
            card.addView(row)
            val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row2.addView(secondaryInRow("Выключить") { preset(0) })
            row2.addView(secondaryInRow("Сброс 1x") { preset(20) })
            card.addView(row2)
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(color(R.color.bg))
            addView(root)
        })
        Shizuku.addRequestPermissionResultListener(listener)
    }

    override fun onDestroy() {
        currentAnim?.cancel()
        Shizuku.removeRequestPermissionResultListener(listener)
        super.onDestroy()
    }

    // ---------- Построение UI ----------

    private fun header(): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, dp(8))
        addView(TextView(this@MainActivity).apply {
            text = "Скорость анимаций"
            setTextColor(color(R.color.text_primary))
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
        })
        addView(TextView(this@MainActivity).apply {
            text = "Настройте и предпросмотрите анимации системы перед применением"
            setTextAppearanceCompat(R.style.HintText)
            setPadding(0, dp(4), 0, 0)
        })
    }

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextAppearanceCompat(R.style.SectionTitle)
    }

    private fun card(build: (LinearLayout) -> Unit): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        build(card)
        return card
    }

    private fun divider(): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
        ).apply { topMargin = dp(14); bottomMargin = dp(6) }
        setBackgroundColor(color(R.color.surface_alt))
    }

    private fun textButton(title: String, primary: Boolean, action: () -> Unit): Button =
        Button(this).apply {
            text = title
            setTextAppearanceCompat(if (primary) R.style.PrimaryButton else R.style.SecondaryButton)
            background = ContextCompat.getDrawable(
                this@MainActivity,
                if (primary) R.drawable.bg_button_primary else R.drawable.bg_button_secondary
            )
            setOnClickListener { action() }
        }

    private fun secondaryInRow(title: String, action: () -> Unit): Button =
        textButton(title, primary = false, action = action).apply {
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginStart = dp(4); marginEnd = dp(4) }
        }

    private fun buildPreviewBlock(): View {
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val stage = FrameLayout(this).apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_stage)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(170)
            )
        }
        previewBox = View(this).apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_preview_box)
            layoutParams = FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER)
        }
        stage.addView(previewBox)
        container.addView(stage)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        row.addView(secondaryInRow("Тест открытия") { lastTest = "open"; playOpen() })
        row.addView(secondaryInRow("Тест закрытия") { lastTest = "close"; playClose() })
        container.addView(row)

        val switchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
            gravity = Gravity.CENTER_VERTICAL
        }
        val autoSwitch = Switch(this).apply {
            text = "Автоповтор (цикл)"
            setTextColor(color(R.color.text_primary))
        }
        autoSwitch.setOnCheckedChangeListener { _, checked ->
            autoRepeat = checked
            if (checked) {
                if (lastTest == null) lastTest = "open"
                replayIfActive()
            }
        }
        switchRow.addView(autoSwitch, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ))
        container.addView(switchRow)

        container.addView(textButton("Сбросить превью", primary = false) {
            autoSwitch.isChecked = false
            autoRepeat = false
            lastTest = null
            currentAnim?.cancel()
            previewBox.apply { alpha = 1f; scaleX = 1f; scaleY = 1f; translationY = 0f }
        })

        container.addView(TextView(this).apply {
            text = "Локальная симуляция на экране — систему не меняет. " +
                "Двигайте ползунки ниже: анимация сразу пересчитается на новых значениях."
            setTextAppearanceCompat(R.style.HintText)
            setPadding(0, dp(12), 0, 0)
        })

        return container
    }

    // ---------- Превью-анимация ----------

    private fun openDurationMs(): Long {
        val windowScale = (bars.getOrNull(0)?.progress ?: 20) / 20f
        val durationScale = (bars.getOrNull(2)?.progress ?: 20) / 20f
        return (baseDurationMs * windowScale * durationScale).toLong().coerceAtLeast(1)
    }

    private fun closeDurationMs(): Long {
        val transitionScale = (bars.getOrNull(1)?.progress ?: 20) / 20f
        val durationScale = (bars.getOrNull(2)?.progress ?: 20) / 20f
        return (baseDurationMs * transitionScale * durationScale).toLong().coerceAtLeast(1)
    }

    private fun playOpen() {
        currentAnim?.cancel()
        previewBox.apply { alpha = 0f; scaleX = 0.7f; scaleY = 0.7f; translationY = 40f }
        val set = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(previewBox, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(previewBox, "scaleX", 0.7f, 1f),
                ObjectAnimator.ofFloat(previewBox, "scaleY", 0.7f, 1f),
                ObjectAnimator.ofFloat(previewBox, "translationY", 40f, 0f)
            )
            duration = openDurationMs()
            interpolator = AccelerateDecelerateInterpolator()
        }
        runWithLoop(set, "open")
    }

    private fun playClose() {
        currentAnim?.cancel()
        previewBox.apply { alpha = 1f; scaleX = 1f; scaleY = 1f; translationY = 0f }
        val set = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(previewBox, "alpha", 1f, 0f),
                ObjectAnimator.ofFloat(previewBox, "scaleX", 1f, 0.7f),
                ObjectAnimator.ofFloat(previewBox, "scaleY", 1f, 0.7f),
                ObjectAnimator.ofFloat(previewBox, "translationY", 0f, 40f)
            )
            duration = closeDurationMs()
            interpolator = AccelerateDecelerateInterpolator()
        }
        runWithLoop(set, "close")
    }

    private fun runWithLoop(set: AnimatorSet, type: String) {
        currentAnim = set
        set.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (autoRepeat) {
                    if (type == "open") { lastTest = "close"; playClose() }
                    else { lastTest = "open"; playOpen() }
                }
            }
        })
        set.start()
    }

    private fun replayIfActive() {
        when (lastTest) {
            "open" -> playOpen()
            "close" -> playClose()
            else -> {}
        }
    }

    // ---------- Применение к системе и Shizuku ----------

    private fun preset(progress: Int) {
        bars.forEach { it.progress = progress }
        replayIfActive()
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

    // ---------- Утилиты ----------

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun color(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun TextView.setTextAppearanceCompat(styleRes: Int) {
        @Suppress("DEPRECATION")
        setTextAppearance(this@MainActivity, styleRes)
    }
}
