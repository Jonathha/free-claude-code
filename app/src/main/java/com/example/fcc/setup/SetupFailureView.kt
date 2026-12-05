package com.example.fcc.setup

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

internal fun setupFailureView(activity: Activity, retry: () -> Unit): LinearLayout =
    LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(Color.rgb(21, 21, 19))
        val padding = (24 * resources.displayMetrics.density).toInt()
        setPadding(padding, padding, padding, padding)
        addView(TextView(activity).apply {
            text = "Não foi possível abrir a configuração. Verifique o Android System WebView e tente novamente."
            setTextColor(Color.rgb(235, 232, 225))
            textSize = 16f
            gravity = Gravity.CENTER
        })
        addView(Button(activity).apply {
            text = "Tentar novamente"
            setOnClickListener { retry() }
        })
    }
