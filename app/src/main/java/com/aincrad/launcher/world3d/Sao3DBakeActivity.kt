package com.aincrad.launcher.world3d

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import com.aincrad.launcher.ui.i18n.tr

/**
 * Memotret ulang model 3D akun (sesi "portraits") di atas layar launcher, lalu menutup diri.
 * Proses sendiri (":bake3d"), jadi tidak mengganggu dunia 3D yang mungkin masih hidup di belakang.
 * Orientasi mengikuti layar di bawahnya. Godot ditutupi panel tunggu.
 */
class Sao3DBakeActivity : Sao3DActivity() {

    override val lockLandscape = false
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(11, 20, 36))
            isClickable = true
            addView(ProgressBar(context))
            addView(TextView(context).apply {
                text = tr("Memperbarui model karakter…")
                setTextColor(Color.WHITE)
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(0, 32, 0, 0)
            })
        }
        addContentView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leave()
        })
        // jaga-jaga bila mesin 3D macet: jangan menahan launcher
        main.postDelayed({ leave() }, TIMEOUT_MS)
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private companion object {
        const val TIMEOUT_MS = 90_000L
    }
}
