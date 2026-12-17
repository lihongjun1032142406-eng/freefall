@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.colonelpanic8.freefall.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.colonelpanic8.freefall.auth.ChatGptAccount
import io.github.colonelpanic8.freefall.control.ScreenControlStatus
import io.github.colonelpanic8.freefall.control.ScreenRouteStatus
import io.github.colonelpanic8.freefall.data.BargeInMode
import io.github.colonelpanic8.freefall.data.FreefallSettings
import io.github.colonelpanic8.freefall.data.OverlayRestMode
import io.github.colonelpanic8.freefall.data.SettingsSnapshot
import io.github.colonelpanic8.freefall.data.ThemeMode
import io.github.colonelpanic8.freefall.data.TtsMode

internal fun Context.openOverlayPermissionSettings() {
    try {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "请在 Android 设置中允许 Freefall 显示在其他应用上层。", Toast.LENGTH_LONG).show()
    }
}

internal fun Context.openAssistantSettings() {
    try {
        startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "打开 Android 设置 → 应用 → 默认应用 → 数字助理应用。", Toast.LENGTH_LONG).show()
        }
    }
}

internal fun Context.openNotificationListenerSettings() {
    try {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "打开 Android 设置 → 通知 → 通知读取、回复与控制。", Toast.LENGTH_LONG).show()
    }
}

internal fun Context.openBatteryOptimizationSettings() {
    try {
        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "请在 Android 设置中将 Freefall 电池使用设为不受限制。", Toast.LENGTH_LONG).show()
        }
    }
}

private enum class SettingsPage {
    MAIN,
    VOICE_ASSISTANT,
}

@Composable
internal fun SettingsSheet(
    settings: SettingsSnapshot,
    account: ChatGptAccount?,
    screenControl: ScreenControlStatus,
    canDrawOverlay: Boolean,
    canReadNotifications: Boolean,
    ignoringBatteryOptimizations: Boolean,
    shizukuSupported: Boolean,
    virtualDisplaySupported: Boolean,
    onDismiss: () -> Unit,
    onEffortChange: (String) -> Unit,
    onPreferredRouteChange: (String) -> Unit,
    onVirtualDisplayChange: (Boolean) -> Unit,
    onAssistantHandsFreeChange: (Boolean) -> Unit,
    onAllowLockedChange: (Boolean) -> Unit,
    onNotificationSummaryChange: (Boolean) -> Unit,
    onRequestMicrophone: () -> Unit,
    microphoneGranted: Boolean,
    defaultAssistant: Boolean,
    onTtsModeChange: (TtsMode) -> Unit,
    onBargeInModeChange: (BargeInMode) -> Unit,
    onAssistantRetriggerInterruptChange: (Boolean) -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRestartShizuku: () -> Unit,
    onRefreshRoutes: () -> Unit,
    onSavePortal: (Int, String) -> Unit,
    onFloatingPillChange: (Boolean) -> Unit,
    onRestModeChange: (OverlayRestMode) -> Unit,
    onTapFeedbackChange: (Boolean) -> Unit,
    onShowInkChange: (Boolean) -> Unit,
    onClearOnStopChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var page by remember { mutableStateOf(SettingsPage.MAIN) }
    var portalPortText by remember(settings.portalPort) { mutableStateOf(settings.portalPort.toString()) }
    var portalTokenText by remember { mutableStateOf("") }
    var showPortalEditor by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        if (page == SettingsPage.VOICE_ASSISTANT) {
            VoiceAssistantSettingsPage(
                settings = settings,
                signedIn = account != null,
                screenControl = screenControl,
                defaultAssistant = defaultAssistant,
                microphoneGranted = microphoneGranted,
                onRequestShizuku = onRequestShizuku,
                onRequestMicrophone = onRequestMicrophone,
                onAllowLockedChange = onAllowLockedChange,
                onNotificationSummaryChange = onNotificationSummaryChange,
                canReadNotifications = canReadNotifications,
                ignoringBatteryOptimizations = ignoringBatteryOptimizations,
                virtualDisplaySupported = virtualDisplaySupported,
                onBack = { page = SettingsPage.MAIN },
                onDone = onDismiss,
                onAssistantHandsFreeChange = onAssistantHandsFreeChange,
                onTtsModeChange = onTtsModeChange,
                onBargeInModeChange = onBargeInModeChange,
                onAssistantRetriggerInterruptChange = onAssistantRetriggerInterruptChange,
            )
            return@ModalBottomSheet
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("设置", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onDismiss) { Text("完成") }
            }

            // 1. Reasoning effort
            SectionLabel("推理强度", trailing = "下次会话生效")
            SegmentedRow(
                options = FreefallSettings.EFFORTS.map { it to it },
                selected = settings.effort,
                onSelect = onEffortChange,
            )

            // 2. Screen control
            SectionLabel("屏幕控制")
            val primaryBackend = settings.backends.firstOrNull() ?: "shizuku"
            SegmentedRow(
                options = listOf("shizuku" to "优先 Shizuku", "portal" to "优先 Portal"),
                selected = primaryBackend,
                onSelect = onPreferredRouteChange,
            )

            if (virtualDisplaySupported) {
                BorderedCard {
                    SettingSwitchRow(
                        title = "虚拟屏幕（实验性）",
                        subtitle =
                            "使用 Shizuku 在独立屏幕中运行已登录的应用。锁屏使用权限由语音助手设置控制。",
                        checked = settings.virtualDisplay,
                        onCheckedChange = onVirtualDisplayChange,
                    )
                }
            }

            // 2b. Voice Assistant (dedicated sub-page)
            SectionLabel("语音助手")
            val bargeInLabel =
                when (settings.bargeInMode) {
                    BargeInMode.OFF -> "语音打断已关闭"
                    BargeInMode.HEADPHONES -> "耳机语音打断"
                    BargeInMode.ALWAYS -> "始终允许语音打断（测试版）"
                }
            val assistantSummary =
                buildList {
                    if (virtualDisplaySupported && settings.assistantHandsFree) add("免手动操作的虚拟屏幕")
                    add(bargeInLabel)
                    if (settings.allowLockedAssistant) add("允许锁屏使用")
                    if (canReadNotifications && settings.shareNotificationSummary) add("通知摘要已开启")
                }.joinToString(" · ")
            BorderedCard(
                modifier = Modifier.clickable { page = SettingsPage.VOICE_ASSISTANT },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("语音助手", style = MaterialTheme.typography.titleMedium)
                        Text(
                            assistantSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "配置 ›",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            BorderedCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    screenControl.routes.forEachIndexed { index, route ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        RouteStatusRow(route)
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (shizukuSupported) {
                            OutlinedButton(
                                onClick = onRequestShizuku,
                                modifier = Modifier.heightIn(min = 40.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text("授权 Shizuku", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onOpenShizuku,
                                modifier = Modifier.heightIn(min = 40.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text("打开 Shizuku", style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onRestartShizuku,
                                modifier = Modifier.heightIn(min = 40.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text("重启", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        OutlinedButton(
                            onClick = { showPortalEditor = !showPortalEditor },
                            modifier = Modifier.heightIn(min = 40.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text("Portal", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (showPortalEditor) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            "本地 Portal 服务（127.0.0.1）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = portalPortText,
                                onValueChange = { portalPortText = it.filter(Char::isDigit).take(5) },
                                label = { Text("端口") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.35f),
                            )
                            OutlinedTextField(
                                value = portalTokenText,
                                onValueChange = { portalTokenText = it },
                                label = { Text(if (settings.hasPortalToken) "更换令牌" else "Bearer 令牌") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(0.65f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onRefreshRoutes) { Text("测试") }
                            Button(
                                onClick = {
                                    val port = portalPortText.toIntOrNull()?.coerceIn(1, 65535) ?: settings.portalPort
                                    onSavePortal(port, portalTokenText)
                                    portalTokenText = ""
                                    showPortalEditor = false
                                    onRefreshRoutes()
                                },
                                modifier = Modifier.heightIn(min = 40.dp),
                            ) {
                                Text("保存 Portal 设置")
                            }
                        }
                    }
                }
            }

            // 3. Overlay
            SectionLabel("SKYDIVE 悬浮窗")
            BorderedCard {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("显示在其他应用上层", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (canDrawOverlay) "已授权 — 绘图和悬浮控制条可用" else "绘图和悬浮控制条需要此权限",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!canDrawOverlay && Build.VERSION.SDK_INT >= 26) {
                            TextButton(onClick = { context.openOverlayPermissionSettings() }) { Text("授权") }
                        } else {
                            LeadGlyph(LeadGlyphKind.FILLED, MaterialTheme.colorScheme.primary)
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "悬浮控制条",
                        subtitle = "显示在应用上方的可拖动控制条",
                        checked = settings.floatingPill,
                        onCheckedChange = onFloatingPillChange,
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("闲置样式", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "控制条闲置 4 秒后的显示方式",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(Modifier.fillMaxWidth(0.45f)) {
                            SegmentedRow(
                                options = listOf("BEAD" to "圆点", "PILL" to "胶囊"),
                                selected = settings.restMode.name,
                                onSelect = { onRestModeChange(OverlayRestMode.valueOf(it)) },
                            )
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "显示 Skydive 点击",
                        subtitle = "点击波纹及滑动轨迹动画",
                        checked = settings.tapFeedback,
                        onCheckedChange = onTapFeedbackChange,
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "显示绘图",
                        subtitle = "隐藏绘图和标注但不清除",
                        checked = settings.showInk,
                        onCheckedChange = onShowInkChange,
                    )
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "停止时清除绘图",
                        subtitle = "会话结束时移除笔迹",
                        checked = settings.clearOnStop,
                        onCheckedChange = onClearOnStopChange,
                    )
                }
            }

            // 4. Appearance
            SectionLabel("外观")
            SegmentedRow(
                options = listOf("SYSTEM" to "跟随系统", "LIGHT" to "浅色", "DARK" to "深色"),
                selected = settings.themeMode.name,
                onSelect = { onThemeModeChange(ThemeMode.valueOf(it)) },
            )

            // 5. Account
            if (account != null) {
                SectionLabel("账号")
                BorderedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(account.description, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "ChatGPT 订阅 · Skydive WebRTC",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Text("退出登录")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@RequiresApi(37)
@Composable
private fun HeadsetPermissionRow() {
    val context = LocalContext.current
    val permission = Manifest.permission.BLUETOOTH_CONNECT

    fun allowed() = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = allowed() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("蓝牙耳机", style = MaterialTheme.typography.titleMedium)
            Text(
                if (granted) {
                    "已授权附近设备，可使用耳机语音指令。"
                } else {
                    "可选：授权附近设备以使用启动 Freefall 的耳机麦克风。"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!granted) TextButton(onClick = { request.launch(permission) }) { Text("授权") }
    }
}

@Composable
private fun VoiceAssistantSettingsPage(
    settings: SettingsSnapshot,
    signedIn: Boolean,
    screenControl: ScreenControlStatus,
    defaultAssistant: Boolean,
    microphoneGranted: Boolean,
    onRequestShizuku: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onAllowLockedChange: (Boolean) -> Unit,
    onNotificationSummaryChange: (Boolean) -> Unit,
    canReadNotifications: Boolean,
    ignoringBatteryOptimizations: Boolean,
    virtualDisplaySupported: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onAssistantHandsFreeChange: (Boolean) -> Unit,
    onTtsModeChange: (TtsMode) -> Unit,
    onBargeInModeChange: (BargeInMode) -> Unit,
    onAssistantRetriggerInterruptChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) { Text("‹ 设置") }
            Text("语音助手", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("完成") }
        }

        SectionLabel("基础配置")
        BorderedCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (signedIn) "已登录 ChatGPT" else "请在主界面登录 ChatGPT。",
                    style = MaterialTheme.typography.titleMedium,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("麦克风", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (microphoneGranted) "已授权" else "语音指令需要此权限",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (!microphoneGranted) TextButton(onClick = onRequestMicrophone) { Text("授权") }
                }
                if (Build.VERSION.SDK_INT >= 37) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    HeadsetPermissionRow()
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Shizuku", style = MaterialTheme.typography.titleMedium)
                        Text(screenControl.shizukuAccess ?: "正在检查可用性…", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (virtualDisplaySupported && !screenControl.shizukuReady) {
                        TextButton(onClick = onRequestShizuku) { Text("配置") }
                    }
                }
                Text("虚拟屏幕", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        !virtualDisplaySupported -> "需要 Android 13 或更高版本以及 Shizuku。"
                        !screenControl.shizukuReady -> "启动 Shizuku 并授权 Freefall 连接。"
                        else -> screenControl.virtualDisplayStatus ?: "将在启动会话时检查。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("数字助理", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (defaultAssistant) "Freefall 已设为默认助理。" else "选择 Freefall 作为助理手势启动的应用。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { context.openAssistantSettings() }) { Text("选择") }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("通知访问权限", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (canReadNotifications) {
                                "已授权。打开虚拟通知列表将向 Skydive 展示通知内容。"
                            } else {
                                "允许 Freefall 在虚拟屏幕中读取、打开和清除通知"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!canReadNotifications) {
                        TextButton(onClick = { context.openNotificationListenerSettings() }) { Text("授权") }
                    } else {
                        LeadGlyph(LeadGlyphKind.FILLED, MaterialTheme.colorScheme.primary)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("不受限制的电池使用", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (ignoringBatteryOptimizations) {
                                "已启用电池优化豁免，可能改善休眠后的连接。"
                            } else {
                                "电池优化豁免可能有助于 Freefall 在休眠后重连。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!ignoringBatteryOptimizations) {
                        TextButton(onClick = { context.openBatteryOptimizationSettings() }) { Text("授权") }
                    } else {
                        LeadGlyph(LeadGlyphKind.FILLED, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 2. Session & speech
        SectionLabel("启动与语音")
        BorderedCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (virtualDisplaySupported) {
                    SettingSwitchRow(
                        title = "免手动操作的虚拟屏幕",
                        subtitle =
                            "启动时开启麦克风和语音回复，即使普通会话中已关闭这些功能。" +
                                "Skydive 将看到虚拟屏幕中的应用列表。",
                        checked = settings.assistantHandsFree,
                        onCheckedChange = onAssistantHandsFreeChange,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "允许锁屏使用",
                        subtitle =
                            "任何启动 Freefall 的人都可以在不解锁的情况下使用你已登录的应用并听到回复。" +
                                "Android 可能点亮锁屏。此设置适用于所有虚拟屏幕会话。",
                        checked = settings.allowLockedAssistant,
                        onCheckedChange = onAllowLockedChange,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow(
                        title = "共享通知摘要",
                        subtitle =
                            "获得通知访问权限后，在每次" +
                                "虚拟会话开始时向 Skydive 发送最多 10 条近期通知，即使未打开列表。",
                        checked = settings.shareNotificationSummary,
                        onCheckedChange = onNotificationSummaryChange,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("普通会话中朗读回复", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "语音助手模式始终朗读回复。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SegmentedRow(
                    options = listOf("OFF" to "关闭", "LOCKED" to "锁屏时", "ALWAYS" to "始终"),
                    selected = settings.ttsMode.name,
                    onSelect = { onTtsModeChange(TtsMode.valueOf(it)) },
                )
            }
        }

        // 3. Interrupting & barge-in
        SectionLabel("打断设置")
        BorderedCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("语音打断", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (settings.bargeInMode) {
                            BargeInMode.OFF -> {
                                "播放语音时暂停麦克风以防止回声。使用打断按钮或助理手势进行打断。"
                            }

                            BargeInMode.HEADPHONES -> {
                                "使用耳机时监听打断，使用扬声器或音频路由未知时暂停麦克风。"
                            }

                            BargeInMode.ALWAYS -> {
                                "扬声器播放时也监听打断。较响的回复或背景噪声可能触发打断。"
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SegmentedRow(
                    options =
                        listOf(
                            BargeInMode.OFF.name to "关闭",
                            BargeInMode.HEADPHONES.name to "耳机",
                            BargeInMode.ALWAYS.name to "始终（测试版）",
                        ),
                    selected = settings.bargeInMode.name,
                    onSelect = { onBargeInModeChange(BargeInMode.valueOf(it)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingSwitchRow(
                    title = "助理手势打断",
                    subtitle =
                        "使用手势停止语音和排队操作。打断将在" +
                            "同一屏幕上启动新对话。请等待聆听状态再讲话。",
                    checked = settings.assistantRetriggerInterrupt,
                    onCheckedChange = onAssistantRetriggerInterruptChange,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun SectionLabel(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun BorderedCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun RouteStatusRow(route: ScreenRouteStatus) {
    val extra = LocalFreefallColors.current
    val (glyph, color) =
        when (route.health) {
            ScreenRouteStatus.Health.READY -> LeadGlyphKind.FILLED to MaterialTheme.colorScheme.primary
            ScreenRouteStatus.Health.SETUP_NEEDED -> LeadGlyphKind.RING to extra.amber
            ScreenRouteStatus.Health.ERROR -> LeadGlyphKind.FILLED to MaterialTheme.colorScheme.error
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LeadGlyph(glyph, color)
        Column(Modifier.weight(1f)) {
            Text(route.label, style = MaterialTheme.typography.titleMedium)
            Text(route.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SegmentedRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceContainerLowest)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) colors.primaryContainer else colors.surfaceContainerLowest)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
