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
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import java.nio.ByteBuffer

object QrCodeUtils {

    private val qrDecodeHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true
    )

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

    fun decodeQrFromYuvBuffer(
        buffer: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int
    ): String? {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0) return null
        return runCatching {
            val dup = buffer.duplicate()
            dup.rewind()
            val remaining = dup.remaining()
            if (remaining <= 0) return null
            val rawBytes = ByteArray(remaining)
            dup.get(rawBytes)
            decodeQrFromYuv(
                yPlaneBytes = rawBytes,
                rowStride = rowStride,
                width = width,
                height = height,
                pixelStride = pixelStride
            )
        }.getOrNull()
    }

    fun decodeQrFromYuv(
        yPlaneBytes: ByteArray,
        rowStride: Int,
        width: Int,
        height: Int,
        pixelStride: Int = 1
    ): String? {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0 || yPlaneBytes.isEmpty()) {
            return null
        }
        return runCatching {
            val tightY = unpackYPlaneTightly(
                yPlaneBytes = yPlaneBytes,
                rowStride = rowStride,
                pixelStride = pixelStride,
                width = width,
                height = height
            ) ?: return null

            val source = PlanarYUVLuminanceSource(
                tightY,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val reader = QRCodeReader()
            val normal = runCatching {
                reader.decode(BinaryBitmap(HybridBinarizer(source)), qrDecodeHints).text
            }.getOrNull()
            if (!normal.isNullOrBlank()) return normal

            reader.reset()
            val inverted = runCatching {
                reader.decode(BinaryBitmap(HybridBinarizer(source.invert())), qrDecodeHints).text
            }.getOrNull()
            inverted?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    internal fun unpackYPlaneTightly(
        yPlaneBytes: ByteArray,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int
    ): ByteArray? {
        if (width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0) return null
        val requiredLastIndex = (height - 1) * rowStride + (width - 1) * pixelStride
        if (requiredLastIndex >= yPlaneBytes.size) return null

        if (pixelStride == 1 && rowStride == width && yPlaneBytes.size >= width * height) {
            return if (yPlaneBytes.size == width * height) yPlaneBytes else yPlaneBytes.copyOf(width * height)
        }

        val tight = ByteArray(width * height)
        if (pixelStride == 1) {
            for (y in 0 until height) {
                System.arraycopy(yPlaneBytes, y * rowStride, tight, y * width, width)
            }
        } else {
            for (y in 0 until height) {
                val srcRow = y * rowStride
                val dstRow = y * width
                for (x in 0 until width) {
                    tight[dstRow + x] = yPlaneBytes[srcRow + x * pixelStride]
                }
            }
        }
        return tight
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
