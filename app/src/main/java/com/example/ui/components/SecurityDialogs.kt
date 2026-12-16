package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.UrlUtils

@Composable
fun ClearBrowsingDataDialog(
    onConfirmClear: (clearHistory: Boolean, clearCookies: Boolean, clearCache: Boolean, clearFormData: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var clearHistory by remember { mutableStateOf(true) }
    var clearCookies by remember { mutableStateOf(false) }
    var clearCache by remember { mutableStateOf(true) }
    var clearFormData by remember { mutableStateOf(true) }

    val anySelected = clearHistory || clearCookies || clearCache || clearFormData

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Xóa dữ liệu duyệt web",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ClearDataCheckboxRow(
                    title = "Lịch sử duyệt web",
                    subtitle = "Danh sách các trang web đã truy cập",
                    checked = clearHistory,
                    onCheckedChange = { clearHistory = it },
                    testTag = "clear_data_history_checkbox"
                )
                ClearDataCheckboxRow(
                    title = "Bộ nhớ đệm & Tệp tạm",
                    subtitle = "Giải phóng dung lượng WebView (làm mới trang)",
                    checked = clearCache,
                    onCheckedChange = { clearCache = it },
                    testTag = "clear_data_cache_checkbox"
                )
                ClearDataCheckboxRow(
                    title = "Cookie & Phiên đăng nhập",
                    subtitle = "Đăng xuất khỏi các trang web đang lưu",
                    checked = clearCookies,
                    onCheckedChange = { clearCookies = it },
                    testTag = "clear_data_cookies_checkbox"
                )
                ClearDataCheckboxRow(
                    title = "Dữ liệu biểu mẫu & Web Storage",
                    subtitle = "Xóa dữ liệu cục bộ trên các trang web",
                    checked = clearFormData,
                    onCheckedChange = { clearFormData = it },
                    testTag = "clear_data_form_checkbox"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmClear(clearHistory, clearCookies, clearCache, clearFormData)
                    onDismiss()
                },
                enabled = anySelected,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_clear_data_button")
            ) {
                Text("Xóa ngay")
            }
        },
        dismissButton = {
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
private fun ClearDataCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PageSecurityInfoDialog(
    tab: BrowserTab,
    isAdBlockEnabled: Boolean,
    isHttpsOnlyEnabled: Boolean,
    isBlockThirdPartyCookiesEnabled: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val isHttps = UrlUtils.isHttps(tab.url)
    val isOffline = tab.url.startsWith("file://", ignoreCase = true)
    val domain = UrlUtils.extractDisplayDomain(tab.url).ifBlank { "Trang web" }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = when {
                    isHttps -> Icons.Rounded.Lock
                    isOffline -> Icons.Rounded.Shield
                    else -> Icons.Rounded.WarningAmber
                },
                contentDescription = null,
                tint = if (isHttps || isOffline) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = domain,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isHttps || isOffline) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = when {
                                isHttps -> "Kết nối được mã hóa (HTTPS)"
                                isOffline -> "Trang lưu ngoại tuyến trên thiết bị"
                                else -> "Kết nối không bảo mật (HTTP)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                isHttps -> "Dữ liệu trao đổi giữa bạn và $domain được mã hóa an toàn."
                                isOffline -> "Đang mở bản sao cục bộ đã lưu."
                                else -> "Tránh nhập mật khẩu hoặc thông tin nhạy cảm trên trang này."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                SecurityStatusRow(
                    icon = Icons.Rounded.Shield,
                    label = "Chặn quảng cáo & theo dõi",
                    value = if (isAdBlockEnabled) "Bật (Đã chặn ${tab.blockedAdsCount} ở tab này)" else "Đang tắt"
                )
                SecurityStatusRow(
                    icon = Icons.Rounded.Https,
                    label = "Tự nâng cấp HTTPS",
                    value = if (isHttpsOnlyEnabled) "Đang bật" else "Đang tắt"
                )
                SecurityStatusRow(
                    icon = Icons.Rounded.Lock,
                    label = "Cookie bên thứ ba",
                    value = if (tab.isIncognito || isBlockThirdPartyCookiesEnabled) "Đang chặn" else "Cho phép"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cài đặt bảo mật")
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

@Composable
private fun SecurityStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
