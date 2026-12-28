package com.diankao.assistant

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.mutableIntStateOf
import com.diankao.assistant.nativeui.*
import com.getcapacitor.BridgeActivity

class MainActivity : BridgeActivity() {
    private lateinit var compose: ComposeView
    private lateinit var repository: StudyRepository
    lateinit var studyBridge: StudyBridge
        private set
    private var legacy = false
    private lateinit var legacyRoot: View
    private val refreshToken = mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(NativeStudyPlugin::class.java)
        studyBridge = StudyBridge { bridge?.webView }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = StudyRepository(this, studyBridge)
        val root = findViewById<FrameLayout>(android.R.id.content)
        legacyRoot = root.getChildAt(0)
        compose = ComposeView(this).apply {
            id = View.generateViewId()
            setContent {
                val dark = isSystemInDarkTheme()
                val refresh = refreshToken.intValue
                SideEffect { if (!legacy) updateSystemBars(dark) }
                DianKaoTheme {
                    StudyApp(repository, refresh, showLegacy = { openCompatibility() })
                }
            }
        }
        root.addView(compose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT))
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (legacy) {
                    legacy=false
                    refreshToken.intValue++
                    legacyRoot.visibility=View.INVISIBLE
                    compose.visibility=View.VISIBLE
                    bridge?.webView?.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    compose.requestFocus()
                } else {
                    isEnabled=false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled=true
                }
            }
        })
        legacyRoot.visibility=View.INVISIBLE
        bridge?.webView?.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }
    private fun updateSystemBars(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    private fun openCompatibility() {
        legacy=true
        updateSystemBars(false)
        compose.visibility=View.GONE
        val bars=ViewCompat.getRootWindowInsets(legacyRoot)?.getInsets(WindowInsetsCompat.Type.systemBars())
        (legacyRoot.layoutParams as? FrameLayout.LayoutParams)?.let {lp->
            if(bars!=null){lp.setMargins(bars.left,bars.top,bars.right,bars.bottom);legacyRoot.layoutParams=lp}
        }
        legacyRoot.visibility=View.VISIBLE
        bridge?.webView?.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }
}
