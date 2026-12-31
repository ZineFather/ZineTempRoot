package com.zinefather.temproot.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zinefather.temproot.core.designsystem.ZineColors
import com.zinefather.temproot.core.designsystem.ZineMono
import com.zinefather.temproot.core.designsystem.ZinePrimaryButton
import com.zinefather.temproot.core.designsystem.ZineTempRootTheme
import com.zinefather.temproot.core.designsystem.ZineCard
import com.zinefather.temproot.ui.screens.CompatibilityScreen
import com.zinefather.temproot.ui.screens.DashboardScreen
import com.zinefather.temproot.ui.screens.DiagnosticsScreen
import com.zinefather.temproot.ui.screens.SessionScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun ZineRoot(viewModel: AppViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ZineTempRootApp(
        state = state,
        events = viewModel.events,
        onRefresh = viewModel::refreshDevice,
        onCheckRoot = viewModel::runRootCheck,
        onRequestRoot = viewModel::requestRoot,
        onEndSession = viewModel::endSession,
        onSetDiagnosticOnly = viewModel::setDiagnosticOnly,
        onRefreshBackend = viewModel::refreshBackend,
        onSavePayloadConfig = viewModel::savePayloadConfig,
        onClearLogs = viewModel::clearLogs,
        onShareReport = viewModel::shareReport,
        onCopyReport = viewModel::copyReport,
    )
}

private enum class ConfirmAction {
    REQUEST_ROOT,
    END_SESSION,
    DISABLE_DIAGNOSTIC,
    CLEAR_LOGS,
}

private data class ConfirmConfig(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val caution: Boolean,
)

/**
 * Full app shell. [startTab] and [initialListIndex] exist so screenshot tests
 * can open a specific view. The interactive app always uses the defaults.
 */
@Composable
fun ZineTempRootApp(
    state: AppUiState,
    events: Flow<AppEvent> = emptyFlow(),
    startTab: AppTab = AppTab.DASHBOARD,
    initialListIndex: Int = 0,
    onRefresh: () -> Unit = {},
    onCheckRoot: () -> Unit = {},
    onRequestRoot: (Boolean) -> Unit = {},
    onEndSession: (Boolean) -> Unit = {},
    onSetDiagnosticOnly: (Boolean, Boolean) -> Unit = { _, _ -> },
    onRefreshBackend: () -> Unit = {},
    onSavePayloadConfig: (String, String) -> Unit = { _, _ -> },
    onClearLogs: (Boolean) -> Unit = {},
    onShareReport: () -> Unit = {},
    onCopyReport: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableStateOf(startTab) }
    var pendingDialog by remember { mutableStateOf<ConfirmAction?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // Hosts such as preview and Paparazzi do not provide a back dispatcher.
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler(enabled = selectedTab != AppTab.DASHBOARD) {
            selectedTab = AppTab.DASHBOARD
        }
    }

    val showMessage: (String) -> Unit = { text ->
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val copyText: (String) -> Unit = { text ->
        clipboard.setText(AnnotatedString(text))
        showMessage("Copied to the clipboard.")
    }

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is AppEvent.Message -> showMessage(event.text)
                is AppEvent.ShareReport -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "ZineTempRoot diagnostic report")
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(send, "Share diagnostic report"))
                    }.onFailure {
                        showMessage("No app is available to share the report.")
                    }
                }

                is AppEvent.CopyReport -> {
                    clipboard.setText(AnnotatedString(event.text))
                    showMessage("Diagnostic report copied to the clipboard.")
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ZineColors.Background),
    ) {
        val useRail = maxWidth >= 840.dp

        val activeScreen: @Composable () -> Unit = {
            when (selectedTab) {
                AppTab.DASHBOARD -> DashboardScreen(
                    state = state,
                    onRefresh = onRefresh,
                    onOpenCompatibility = { selectedTab = AppTab.COMPATIBILITY },
                    onOpenSession = { selectedTab = AppTab.SESSION },
                )

                AppTab.COMPATIBILITY -> CompatibilityScreen(
                    state = state,
                    initialListIndex = initialListIndex,
                    onCopyText = copyText,
                    onOpenUrl = { url ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }.onFailure {
                            showMessage("No browser is available to open the research source.")
                        }
                    },
                )

                AppTab.SESSION -> SessionScreen(
                    state = state,
                    initialListIndex = initialListIndex,
                    onCheckRoot = onCheckRoot,
                    onAskRequestRoot = { pendingDialog = ConfirmAction.REQUEST_ROOT },
                    onAskEndSession = { pendingDialog = ConfirmAction.END_SESSION },
                    onAskDisableDiagnostic = { pendingDialog = ConfirmAction.DISABLE_DIAGNOSTIC },
                    onEnableDiagnostic = { onSetDiagnosticOnly(true, true) },
                    onRefreshBackend = onRefreshBackend,
                    onSavePayloadConfig = onSavePayloadConfig,
                )

                AppTab.DIAGNOSTICS -> DiagnosticsScreen(
                    state = state,
                    initialListIndex = initialListIndex,
                    onCheckRoot = onCheckRoot,
                    onShareReport = onShareReport,
                    onCopyReport = onCopyReport,
                    onAskClearLogs = { pendingDialog = ConfirmAction.CLEAR_LOGS },
                )
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                ZineSideRail(
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it },
                )
                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                    ) {
                        activeScreen()
                    }
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    ZineBottomBar(
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize(),
                ) {
                    activeScreen()
                }
            }
        }

        pendingDialog?.let { action ->
            val config = dialogConfig(action, state)
            ConfirmDialog(
                config = config,
                onConfirm = {
                    pendingDialog = null
                    when (action) {
                        ConfirmAction.REQUEST_ROOT -> onRequestRoot(true)
                        ConfirmAction.END_SESSION -> onEndSession(true)
                        ConfirmAction.DISABLE_DIAGNOSTIC -> onSetDiagnosticOnly(false, true)
                        ConfirmAction.CLEAR_LOGS -> onClearLogs(true)
                    }
                },
                onDismiss = { pendingDialog = null },
            )
        }
    }
}

private fun dialogConfig(action: ConfirmAction, state: AppUiState): ConfirmConfig = when (action) {
    ConfirmAction.REQUEST_ROOT -> ConfirmConfig(
        title = "Request temporary root?",
        body = "This asks the attached research backend \"${state.session.availability.displayName}\" to run a device-specific kernel exploit.\n\n" +
            "• The operation can crash or reboot the phone.\n" +
            "• Root lasts only until a full reboot.\n" +
            "• The bootloader stays locked. Boot, recovery and vbmeta are not changed.\n\n" +
            "Continue only on an exact-match device.",
        confirmLabel = "Continue and request",
        caution = true,
    )

    ConfirmAction.END_SESSION -> ConfirmConfig(
        title = "End temporary root?",
        body = "The app will ask the backend to stop root. A full reboot also ends the session. " +
            "This does not restore or change any persistent partition.",
        confirmLabel = "End session",
        caution = false,
    )

    ConfirmAction.DISABLE_DIAGNOSTIC -> ConfirmConfig(
        title = "Turn off diagnostic-only mode?",
        body = "The software gate will stop blocking root requests. No research backend is attached in this build, " +
            "so no privileged action can run. Root activation still needs an attached backend and a separate confirmation.",
        confirmLabel = "Turn off gate",
        caution = true,
    )

    ConfirmAction.CLEAR_LOGS -> ConfirmConfig(
        title = "Clear local session log?",
        body = "This removes log history stored in this app's private folder. One new entry records that the log was cleared. " +
            "Reports you already shared are not affected.",
        confirmLabel = "Clear log",
        caution = false,
    )
}

@Composable
private fun ConfirmDialog(
    config: ConfirmConfig,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZineColors.SurfaceRaised,
        shape = RoundedCornerShape(26.dp),
        titleContentColor = ZineColors.Text,
        textContentColor = ZineColors.TextMuted,
        modifier = Modifier.padding(horizontal = 6.dp),
        title = {
            Text(
                text = config.title,
                style = MaterialTheme.typography.headlineSmall,
                color = ZineColors.Text,
            )
        },
        text = {
            Text(
                text = config.body,
                style = MaterialTheme.typography.bodyMedium,
                color = ZineColors.TextMuted,
            )
        },
        confirmButton = {
            ZinePrimaryButton(
                text = config.confirmLabel,
                onClick = onConfirm,
                containerColor = if (config.caution) ZineColors.Warning else ZineColors.Primary,
                contentColor = if (config.caution) Color(0xFF2B1700) else ZineColors.OnPrimary,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZineColors.TextMuted,
                )
            }
        },
    )
}

@Composable
private fun ZineBottomBar(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    Surface(
        color = ZineColors.Surface,
        border = BorderStroke(1.dp, ZineColors.Outline.copy(alpha = 0.7f)),
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            AppTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selectedTab,
                    onClick = { onSelect(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ZineColors.OnPrimary,
                        selectedTextColor = ZineColors.Primary,
                        indicatorColor = ZineColors.Primary,
                        unselectedIconColor = ZineColors.TextMuted,
                        unselectedTextColor = ZineColors.TextMuted,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ZineSideRail(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    Surface(
        color = ZineColors.Surface,
        border = BorderStroke(1.dp, ZineColors.Outline.copy(alpha = 0.7f)),
    ) {
        NavigationRail(
            containerColor = Color.Transparent,
            windowInsets = WindowInsets(0, 0, 0, 0),
            header = {
                Column(
                    modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZineColors.Primary,
                        contentColor = ZineColors.OnPrimary,
                    ) {
                        Text(
                            text = "Z",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "TEMP\nROOT",
                        style = ZineMono.Tiny.copy(letterSpacing = 1.2.sp),
                        color = ZineColors.TextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            },
        ) {
            AppTab.entries.forEach { tab ->
                NavigationRailItem(
                    selected = tab == selectedTab,
                    onClick = { onSelect(tab) },
                    icon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ZineColors.OnPrimary,
                        selectedTextColor = ZineColors.Primary,
                        indicatorColor = ZineColors.Primary,
                        unselectedIconColor = ZineColors.TextMuted,
                        unselectedTextColor = ZineColors.TextMuted,
                    ),
                )
            }
        }
    }
}
