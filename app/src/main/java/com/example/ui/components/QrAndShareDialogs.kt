package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.browser.QrCodeUtils
import java.util.concurrent.Executors

@Composable
fun ShareLinkDialog(
    title: String,
    url: String,
    onShareExternal: () -> Unit,
    onCopyUrl: () -> Unit,
    onDismiss: () -> Unit
) {
    val qrBitmap = remember(url) {
        QrCodeUtils.generateQrBitmap(url, sizePx = 440)?.asImageBitmap()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Chia sẻ & Mã QR",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Mã QR cho liên kết hiện tại",
                            modifier = Modifier
                                .size(200.dp)
                                .padding(12.dp)
                                .testTag("share_qr_image")
                        )
                    }
                    Text(
                        text = "Quét mã QR bằng thiết bị khác để mở nhanh",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title.ifBlank { "Liên kết" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onCopyUrl()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("share_copy_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sao chép")
                    }
                    Button(
                        onClick = {
                            onShareExternal()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("share_system_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chia sẻ")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

@Composable
fun LinkContextMenuDialog(
    linkUrl: String,
    onOpenNewTab: (String) -> Unit,
    onOpenIncognitoTab: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onDownloadUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = linkUrl,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinkContextOption(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "Mở trong tab mới",
                    onClick = {
                        onOpenNewTab(linkUrl)
                        onDismiss()
                    },
                    testTag = "link_ctx_new_tab"
                )
                LinkContextOption(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "Mở trong tab ẩn danh mới",
                    onClick = {
                        onOpenIncognitoTab(linkUrl)
                        onDismiss()
                    },
                    testTag = "link_ctx_incognito_tab"
                )
                LinkContextOption(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Sao chép liên kết",
                    onClick = {
                        onCopyUrl(linkUrl)
                        onDismiss()
                    },
                    testTag = "link_ctx_copy"
                )
                LinkContextOption(
                    icon = Icons.Rounded.Download,
                    label = "Tải xuống liên kết",
                    onClick = {
                        onDownloadUrl(linkUrl)
                        onDismiss()
                    },
                    testTag = "link_ctx_download"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun LinkContextOption(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun QrScannerSheet(
    onQrScanned: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val hasCameraHardware = remember(context) {
        runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        }.getOrDefault(false)
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableStateOf(0) }

    val hasScanned = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRequestedOnce = true
        hasCameraPermission = granted
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasCameraHardware) {
        if (hasCameraHardware && !hasCameraPermission) {
            permissionRequestedOnce = true
            runCatching { permissionLauncher.launch(Manifest.permission.CAMERA) }
                .onFailure { cameraError = "Không thể mở hộp thoại xin quyền Camera." }
        }
    }

    val previewView = remember(context) {
        runCatching {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }.getOrNull()
    }

    if (hasCameraHardware && hasCameraPermission && previewView != null) {
        DisposableEffect(lifecycleOwner, previewView, retryToken) {
            val analysisExecutor = Executors.newSingleThreadExecutor()
            val disposed = java.util.concurrent.atomic.AtomicBoolean(false)
            var boundProvider: ProcessCameraProvider? = null
            cameraError = null

            runCatching {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener(
                    {
                        if (disposed.get()) return@addListener
                        runCatching {
                            val cameraProvider = cameraProviderFuture.get()
                            boundProvider = cameraProvider

                            val selector = when {
                                runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false) ->
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                else -> null
                            }

                            if (selector == null) {
                                cameraError = "Không tìm thấy camera khả dụng trên thiết bị."
                                return@addListener
                            }

                            val preview = Preview.Builder().build().apply {
                                surfaceProvider = previewView.surfaceProvider
                            }
                            val analysisResolution = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(1280, 720),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                            val analysis = ImageAnalysis.Builder()
                                .setResolutionSelector(analysisResolution)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .apply {
                                    setAnalyzer(analysisExecutor) { imageProxy ->
                                        try {
                                            if (disposed.get() || hasScanned.get()) {
                                                return@setAnalyzer
                                            }
                                            val yPlane = imageProxy.planes.firstOrNull() ?: return@setAnalyzer
                                            val decoded = QrCodeUtils.decodeQrFromYuvBuffer(
                                                buffer = yPlane.buffer,
                                                rowStride = yPlane.rowStride,
                                                pixelStride = yPlane.pixelStride,
                                                width = imageProxy.width,
                                                height = imageProxy.height
                                            )
                                            if (!decoded.isNullOrBlank() && hasScanned.compareAndSet(false, true)) {
                                                previewView.post {
                                                    if (!disposed.get()) {
                                                        onQrScanned(decoded)
                                                    }
                                                }
                                            }
                                        } catch (_: Throwable) {
                                            // Prevent background frame decode exception from crashing app
                                        } finally {
                                            runCatching { imageProxy.close() }
                                        }
                                    }
                                }

                            cameraProvider.unbindAll()
                            val cam = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                analysis
                            )
                            activeCamera = cam
                            hasFlashUnit = runCatching { cam.cameraInfo.hasFlashUnit() }.getOrDefault(false)
                        }.onFailure { err ->
                            cameraError = "Không thể khởi động camera (${err.localizedMessage ?: "lỗi thiết bị"})."
                        }
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }.onFailure { err ->
                cameraError = "Không thể kết nối dịch vụ Camera (${err.localizedMessage ?: "lỗi thiết bị"})."
            }

            onDispose {
                disposed.set(true)
                runCatching {
                    if (torchEnabled) {
                        activeCamera?.cameraControl?.enableTorch(false)
                    }
                }
                activeCamera = null
                hasFlashUnit = false
                torchEnabled = false
                runCatching { boundProvider?.unbindAll() }
                runCatching { analysisExecutor.shutdownNow() }
            }
        }
    }

    Surface(
        color = Color.Black,
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                !hasCameraHardware -> {
                    QrFallbackMessage(
                        title = "Thiết bị không hỗ trợ Camera",
                        subtitle = "Velo không phát hiện camera trên thiết bị này để quét mã QR.",
                        actionLabel = null,
                        onAction = null
                    )
                }

                !hasCameraPermission -> {
                    val hostActivity = context as? Activity
                    val canShowRationale = hostActivity != null &&
                        ActivityCompat.shouldShowRequestPermissionRationale(hostActivity, Manifest.permission.CAMERA)
                    val openAppSettings: () -> Unit = {
                        val settingsIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(settingsIntent) }
                    }
                    QrFallbackMessage(
                        title = "Cần quyền Camera để quét mã QR",
                        subtitle = if (permissionRequestedOnce && !canShowRationale) {
                            "Quyền Camera đang bị từ chối. Hãy mở Cài đặt ứng dụng để cấp quyền Camera cho Velo."
                        } else {
                            "Velo chỉ dùng camera khi bạn mở màn hình quét mã QR."
                        },
                        actionLabel = if (permissionRequestedOnce && !canShowRationale) "Mở cài đặt" else "Cấp quyền Camera",
                        onAction = {
                            if (permissionRequestedOnce && !canShowRationale) {
                                openAppSettings()
                            } else {
                                permissionRequestedOnce = true
                                runCatching { permissionLauncher.launch(Manifest.permission.CAMERA) }
                                    .onFailure { openAppSettings() }
                            }
                        }
                    )
                }

                cameraError != null || previewView == null -> {
                    QrFallbackMessage(
                        title = "Không thể mở máy ảnh",
                        subtitle = cameraError ?: "Vui lòng kiểm tra xem ứng dụng khác có đang dùng camera không.",
                        actionLabel = "Thử lại",
                        onAction = { retryToken += 1 }
                    )
                }

                else -> {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .size(240.dp)
                            .align(Alignment.Center)
                            .border(2.5.dp, Color.White, RoundedCornerShape(22.dp))
                    )
                }
            }

            // Top Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .testTag("qr_scanner_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White
                    )
                }

                if (hasCameraPermission && hasFlashUnit && cameraError == null) {
                    IconButton(
                        onClick = {
                            val next = !torchEnabled
                            val ok = runCatching {
                                activeCamera?.cameraControl?.enableTorch(next)
                                true
                            }.getOrDefault(false)
                            if (ok) {
                                torchEnabled = next
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .testTag("qr_scanner_torch_button")
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = "Đèn pin",
                            tint = Color.White
                        )
                    }
                }
            }

            if (hasCameraHardware && hasCameraPermission && cameraError == null && previewView != null) {
                Text(
                    text = "Đưa mã QR vào khung hình để mở liên kết",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 36.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun QrFallbackMessage(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.QrCodeScanner,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.78f),
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(actionLabel)
            }
        }
    }
}
