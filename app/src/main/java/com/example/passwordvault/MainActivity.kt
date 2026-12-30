package com.example.passwordvault

import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.passwordvault.data.datastore.SettingsStore
import com.example.passwordvault.domain.model.AppThemeMode
import com.example.passwordvault.ui.navigation.VaultNavHost
import com.example.passwordvault.ui.navigation.VaultSession
import com.example.passwordvault.ui.search.SearchQueryHolder
import com.example.passwordvault.ui.theme.PasswordVaultTheme
import com.example.passwordvault.util.AppLockManager
import com.example.passwordvault.util.ClipboardHelper
import com.example.passwordvault.util.LockEventBus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var appLockManager: AppLockManager
    @Inject lateinit var clipboardHelper: ClipboardHelper
    @Inject lateinit var lockEventBus: LockEventBus
    @Inject lateinit var vaultSession: VaultSession
    @Inject lateinit var searchQueryHolder: SearchQueryHolder
    @Inject lateinit var settingsStore: SettingsStore

    private var themeMode by mutableStateOf(AppThemeMode.DARK)
    private var hasBackgrounded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 防止截屏、录屏与最近任务缩略图泄露明文
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                hasBackgrounded = true
                appLockManager.onBackground()
            }

            override fun onStart(owner: LifecycleOwner) {
                if (!hasBackgrounded) return
                lifecycleScope.launch {
                    clipboardHelper.clearIfExpiredOnStart()
                    if (appLockManager.onForeground()) {
                        lockEventBus.emit()
                    }
                }
            }
        })
        // 主题模式持久化在 Room 中，切换后立即重组并同步系统状态栏 / 导航栏配色
        lifecycleScope.launch {
            settingsStore.observeVaultSettings()
                .map { it.themeMode }
                .distinctUntilChanged()
                .collect { mode ->
                    themeMode = mode
                    applySystemBars(mode)
                }
        }
        setContent {
            PasswordVaultTheme(themeMode = themeMode) {
                VaultNavHost(
                    lockEventBus = lockEventBus,
                    session = vaultSession,
                    searchQueryHolder = searchQueryHolder
                )
            }
        }
    }

    private fun applySystemBars(mode: AppThemeMode) {
        val isLight = mode == AppThemeMode.LIGHT
        val barColor = ContextCompat.getColor(
            this,
            if (isLight) R.color.surface_light else R.color.space_900
        )
        if (Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            window.statusBarColor = barColor
            @Suppress("DEPRECATION")
            window.navigationBarColor = barColor
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        appLockManager.recordInteraction()
        return super.dispatchTouchEvent(ev)
    }
}
