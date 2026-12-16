package com.example.browser

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

object QrCodeUtils {

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank() || sizePx <= 0) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val pixels = IntArray(sizePx * sizePx)
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        }.getOrNull()
    }

    fun decodeQrFromYuv(
        yPlaneBytes: ByteArray,
        rowStride: Int,
        width: Int,
        height: Int
    ): String? {
        if (width <= 0 || height <= 0 || yPlaneBytes.isEmpty()) return null
        return runCatching {
            val source = PlanarYUVLuminanceSource(
                yPlaneBytes,
                rowStride,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(bitmap).text?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}

object IncognitoBiometricHelper {

    fun canAuthenticate(context: Context): Boolean {
        return runCatching {
            val manager = BiometricManager.from(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                val hasDeviceSecure = km?.isDeviceSecure == true
                val hasBiometric = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                    BiometricManager.BIOMETRIC_SUCCESS
                hasBiometric || hasDeviceSecure
            }
        }.getOrDefault(false)
    }

    fun isRecoverableHardwareOrCredentialUnavailable(errorCode: Int): Boolean {
        return errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
            errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT ||
            errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE ||
            errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL ||
            errorCode == BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED ||
            errorCode == BiometricPrompt.ERROR_VENDOR
    }

    fun promptUnlock(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFallbackDirectUnlock: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed || !canAuthenticate(activity)) {
            onFallbackDirectUnlock()
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = runCatching {
            BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (isRecoverableHardwareOrCredentialUnavailable(errorCode)) {
                            onFallbackDirectUnlock()
                        } else if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            onError(errString.toString())
                        }
                    }
                }
            )
        }.getOrNull()

        if (prompt == null) {
            onFallbackDirectUnlock()
            return
        }

        val info = runCatching {
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Mở khóa Tab Ẩn danh")
                .setSubtitle("Xác thực vân tay hoặc mã PIN thiết bị để tiếp tục")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            builder.build()
        }.getOrNull()

        if (info == null) {
            onFallbackDirectUnlock()
            return
        }

        runCatching {
            prompt.authenticate(info)
        }.onFailure {
            onFallbackDirectUnlock()
        }
    }
}
