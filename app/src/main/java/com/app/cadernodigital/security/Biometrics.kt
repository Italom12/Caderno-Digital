package com.app.cadernodigital.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Biometria do aparelho (digital, rosto) com a senha/padrão da tela de bloqueio como alternativa,
 * pelo androidx.biometric. Abaixo do Android 9 o aparelho só oferece a biometria, sem a credencial.
 */
object Biometrics {

    private fun authenticators(): Int =
        if (android.os.Build.VERSION.SDK_INT >= 28) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK

    /** Se o aparelho tem biometria ou credencial de tela de bloqueio cadastrada. */
    fun available(ctx: Context): Boolean = runCatching {
        BiometricManager.from(ctx).canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)

    /**
     * Mostra o pedido do sistema. [onResult] recebe true quando o usuário se identificou, false quando
     * cancelou ou falhou de vez (uma digital errada só pede de novo, sem chamar [onResult]).
     */
    fun prompt(activity: FragmentActivity, title: String, subtitle: String, cancelLabel: String, onResult: (Boolean) -> Unit) {
        val auth = authenticators()
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(auth)
            .apply { if (auth and DEVICE_CREDENTIAL == 0) setNegativeButtonText(cancelLabel) }
            .build()
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
        })
        runCatching { prompt.authenticate(info) }.onFailure { onResult(false) }
    }
}
