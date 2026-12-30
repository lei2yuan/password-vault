package com.example.passwordvault.util

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 生物识别入口：仅用于快速解锁，失败后回退主密码，不保存生物特征。
 *
 * 关于人脸：很多国产手机的人脸识别属于 Android 的 BIOMETRIC_WEAK（2D 人脸），
 * 只声明 BIOMETRIC_STRONG 会把人脸过滤掉，只剩指纹。这里同时允许 STRONG 与 WEAK，
 * 让系统弹窗按机型提供“指纹 / 人脸 / 指纹或人脸”的可用方式。
 */
@Singleton
class BiometricAuthHelper @Inject constructor() {

    companion object {
        /**
         * 允许的生物识别能力：强生物识别（指纹、3D 人脸）与弱生物识别（2D 人脸）都接受。
         * 注意不能与 DEVICE_CREDENTIAL 混用，否则无法再使用 negative button。
         */
        private const val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
    }

    fun isAvailable(activity: FragmentActivity): Boolean {
        return availabilityError(activity) == null
    }

    /** 返回生物识别不可用的具体原因；null 表示可用（系统中至少录入一种指纹/人脸） */
    fun availabilityError(activity: FragmentActivity): String? {
        return when (BiometricManager.from(activity).canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> null
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "当前设备未提供指纹 / 人脸识别硬件"
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "生物识别硬件暂不可用，请稍后重试"
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "未录入指纹或人脸，请先在手机系统设置中录入"
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "需先更新系统生物识别安全组件"
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> "当前系统不支持向应用提供生物识别认证"
            else -> "当前设备生物识别不可用，请使用主密码解锁"
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "生物识别解锁",
        subtitle: String = "验证指纹或人脸以打开保险箱",
        onSuccess: () -> Unit,
        onFallback: (String?) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        var failedCount = 0
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // 用户主动取消或点“使用主密码”时静默回退，不报错
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        onFallback(null)
                    } else {
                        onFallback(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    failedCount++
                    if (failedCount >= 3) {
                        onFallback("生物识别失败次数过多，请使用主密码解锁")
                    }
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .setNegativeButtonText("使用主密码")
            .build()
        prompt.authenticate(info)
    }
}
