package com.mmwtl.atlascodecfix

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: CodecFixViewModel by viewModels {
        CodecFixViewModel.Factory(application as CodecFixApp)
    }
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val screenState by viewModel.state.collectAsState()
            AtlasCodecFixTheme {
                CodecFixScreen(
                    state = screenState,
                    onAdbEnabledChange = viewModel::setAdbEnabled,
                    onHostChange = viewModel::setAdbHost,
                    onAdbModeChange = viewModel::setAdbMode,
                    onPortChange = viewModel::setAdbPort,
                    onConnect = viewModel::connectAdb,
                    onDisconnect = viewModel::disconnectAdb,
                    onVariantSelected = viewModel::selectVariant,
                    onApply = viewModel::requestApplySelectedVariant,
                    onRefresh = viewModel::refreshCurrentVariant,
                    onPreflight = viewModel::runPreflightCheck,
                    onDiagnostics = viewModel::runDiagnostics,
                    onExportAnalysis = viewModel::exportAnalysisBundle,
                    onAutoApplyCodecFixChange = viewModel::setAutoApplyCodecFix,
                    onAutoApplyDelayChange = viewModel::setAutoApplyDelay,
                    onOpenAccessibilitySettings = ::openAccessibilitySettings,
                    onSkipCompatibilityCheckChange = viewModel::setSkipCompatibilityCheck,
                    onLoadCodecs = viewModel::loadAvailableCodecs,
                    onHideCodecs = viewModel::hideAvailableCodecs,
                    onCodecHardwareChange = viewModel::setCodecHardwareFilter,
                    onCodecSoftwareChange = viewModel::setCodecSoftwareFilter,
                    onCodecAudioChange = viewModel::setCodecAudioFilter,
                    onCodecVideoChange = viewModel::setCodecVideoFilter,
                    onErrorNotificationsChange = ::setErrorNotificationsEnabled,
                    onAotTabOpened = viewModel::onAotTabOpened,
                    onAotRefresh = viewModel::refreshAotStatus,
                    onAotCompileOutdated = viewModel::compileOutdatedAot,
                    onAotCompilePackage = viewModel::compileAotPackage,
                    aotPickerEvents = AotPickerEvents(
                        onOpen = viewModel::openAotPicker,
                        onQueryChange = viewModel::setAotPickerQuery,
                        onShowSystemChange = viewModel::setAotPickerShowSystem,
                        onToggle = viewModel::toggleAotPickerApp,
                        onConfirm = viewModel::confirmAotPicker,
                        onDismiss = viewModel::dismissAotPicker
                    ),
                    onAutoAotCompileChange = viewModel::setAutoAotCompile,
                    onAutoDisableHotspotChange = viewModel::setAutoDisableHotspot,
                    onBtTabOpened = viewModel::onBtTabOpened,
                    onBtRefresh = viewModel::refreshBtStatus,
                    onBtRunManual = viewModel::runBtFallbackManual,
                    onAutoBtFallbackChange = viewModel::setAutoBtFallback,
                    onSaveSystemSnapshot = viewModel::saveSystemSnapshot,
                    onRestoreSystemSnapshot = viewModel::restoreSystemSnapshot,
                    onConfirmApply = viewModel::confirmApply,
                    onDismissConfirmation = viewModel::dismissApplyConfirmation
                )
            }
        }
    }

    private fun setErrorNotificationsEnabled(enabled: Boolean) {
        if (enabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setErrorNotificationsEnabled(enabled)
        }
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Accessibility settings screen is unavailable", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Accessibility settings screen is unavailable", error)
        }

        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "System settings screen is unavailable", error)
            Toast.makeText(this, R.string.no_accessibility_settings, Toast.LENGTH_LONG).show()
        } catch (error: SecurityException) {
            Log.w(TAG, "System settings screen is unavailable", error)
            Toast.makeText(this, R.string.no_accessibility_settings, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        private const val TAG = "AtlasCodecFix"
    }
}

private val WIDE_LAYOUT_BREAKPOINT = 600.dp
private val CONTENT_MAX_WIDTH = 760.dp
private val CONTROL_CORNER = 8.dp
private val CARD_CORNER = 12.dp

@Composable
private fun CodecFixScreen(
    state: CodecFixScreenState,
    onAdbEnabledChange: (Boolean) -> Unit,
    onHostChange: (String) -> Unit,
    onAdbModeChange: (AdbEndpointMode) -> Unit,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onVariantSelected: (HevcCodecFixVariant) -> Unit,
    onApply: () -> Unit,
    onRefresh: () -> Unit,
    onPreflight: () -> Unit,
    onDiagnostics: () -> Unit,
    onExportAnalysis: () -> Unit,
    onAutoApplyCodecFixChange: (Boolean) -> Unit,
    onAutoApplyDelayChange: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSkipCompatibilityCheckChange: (Boolean) -> Unit,
    onLoadCodecs: () -> Unit,
    onHideCodecs: () -> Unit,
    onCodecHardwareChange: (Boolean) -> Unit,
    onCodecSoftwareChange: (Boolean) -> Unit,
    onCodecAudioChange: (Boolean) -> Unit,
    onCodecVideoChange: (Boolean) -> Unit,
    onErrorNotificationsChange: (Boolean) -> Unit,
    onAotTabOpened: () -> Unit,
    onAotRefresh: () -> Unit,
    onAotCompileOutdated: () -> Unit,
    onAotCompilePackage: (AotPackage) -> Unit,
    aotPickerEvents: AotPickerEvents,
    onAutoAotCompileChange: (Boolean) -> Unit,
    onAutoDisableHotspotChange: (Boolean) -> Unit,
    onBtTabOpened: () -> Unit,
    onBtRefresh: () -> Unit,
    onBtRunManual: () -> Unit,
    onAutoBtFallbackChange: (Boolean) -> Unit,
    onSaveSystemSnapshot: () -> Unit,
    onRestoreSystemSnapshot: () -> Unit,
    onConfirmApply: () -> Unit,
    onDismissConfirmation: () -> Unit
) {
    state.confirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = onDismissConfirmation,
            title = { Text(stringResource(R.string.risk_confirmation_title)) },
            text = {
                Text(
                    stringResource(
                        if (confirmation.reason == ConfirmationReason.EXPERIMENTAL) {
                            R.string.experimental_warning
                        } else {
                            R.string.risky_warning
                        },
                        confirmation.variant.title
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmApply) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirmation) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(CARD_CORNER)
        )
    }

    state.aotPicker?.let { picker -> AotPickerDialog(picker, aotPickerEvents) }

    var selectedTab by rememberSaveable { mutableStateOf(CodecFixTab.PROFILE) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth >= WIDE_LAYOUT_BREAKPOINT
        val horizontalPadding = if (isWide) 20.dp else 16.dp

        Column(modifier = Modifier.fillMaxSize()) {
            TopStatusBar(
                state = state,
                horizontalPadding = horizontalPadding,
                onOpenSettings = { selectedTab = CodecFixTab.SETTINGS }
            )

            if (!isWide) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = { SectionDivider() }
                ) {
                    CodecFixTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            text = {
                                Text(
                                    text = stringResource(tab.titleRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            } else {
                SectionDivider()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (isWide) {
                    SideNavigationRail(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // A separate composition per tab gives each tab its own scroll position.
                key(selectedTab) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalPadding, vertical = 14.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = CONTENT_MAX_WIDTH),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (selectedTab) {
                                CodecFixTab.PROFILE -> ProfileTab(
                                    state = state,
                                    onVariantSelected = onVariantSelected,
                                    onApply = onApply,
                                    onRefresh = onRefresh,
                                    onAutoApplyCodecFixChange = onAutoApplyCodecFixChange,
                                    onOpenConnection = { selectedTab = CodecFixTab.SETTINGS }
                                )
                                CodecFixTab.AOT -> AotTab(
                                    state = state,
                                    onOpened = onAotTabOpened,
                                    onRefresh = onAotRefresh,
                                    onCompileOutdated = onAotCompileOutdated,
                                    onCompilePackage = onAotCompilePackage,
                                    onPickApps = aotPickerEvents.onOpen,
                                    onAutoAotCompileChange = onAutoAotCompileChange,
                                    onOpenConnection = { selectedTab = CodecFixTab.SETTINGS }
                                )
                                CodecFixTab.BLUETOOTH -> BluetoothTab(
                                    state = state,
                                    onOpened = onBtTabOpened,
                                    onRefresh = onBtRefresh,
                                    onRunManual = onBtRunManual,
                                    onAutoBtFallbackChange = onAutoBtFallbackChange,
                                    onOpenConnection = { selectedTab = CodecFixTab.SETTINGS }
                                )
                                CodecFixTab.STATE -> SystemStateTab(
                                    state = state,
                                    onSave = onSaveSystemSnapshot,
                                    onRestore = onRestoreSystemSnapshot,
                                    onOpenConnection = { selectedTab = CodecFixTab.SETTINGS }
                                )
                                CodecFixTab.SETTINGS -> SettingsTab(
                                    state = state,
                                    isWide = isWide,
                                    onAdbEnabledChange = onAdbEnabledChange,
                                    onHostChange = onHostChange,
                                    onAdbModeChange = onAdbModeChange,
                                    onPortChange = onPortChange,
                                    onConnect = onConnect,
                                    onDisconnect = onDisconnect,
                                    onAutoApplyDelayChange = onAutoApplyDelayChange,
                                    onAutoDisableHotspotChange = onAutoDisableHotspotChange,
                                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                                    onErrorNotificationsChange = onErrorNotificationsChange,
                                    onPreflight = onPreflight,
                                    onDiagnostics = onDiagnostics,
                                    onExportAnalysis = onExportAnalysis,
                                    onSkipCompatibilityCheckChange = onSkipCompatibilityCheckChange,
                                    onLoadCodecs = onLoadCodecs,
                                    onHideCodecs = onHideCodecs,
                                    onCodecHardwareChange = onCodecHardwareChange,
                                    onCodecSoftwareChange = onCodecSoftwareChange,
                                    onCodecAudioChange = onCodecAudioChange,
                                    onCodecVideoChange = onCodecVideoChange
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideNavigationRail(
    selectedTab: CodecFixTab,
    onSelectTab: (CodecFixTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(164.dp)
            .fillMaxHeight()
            .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CodecFixTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                    )
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelectTab(tab) }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                )
                Text(
                    text = stringResource(tab.titleRes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TopStatusBar(
    state: CodecFixScreenState,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onOpenSettings: () -> Unit
) {
    val (chipLabel, indicatorColor) = when (state.connectionState) {
        AdbConnectionState.Connected ->
            stringResource(R.string.adb_connected) to MaterialTheme.colorScheme.primary
        AdbConnectionState.Connecting ->
            stringResource(R.string.adb_connecting) to MaterialTheme.colorScheme.onSurfaceVariant
        AdbConnectionState.Disconnected ->
            stringResource(R.string.adb_disconnected) to MaterialTheme.colorScheme.outline
        is AdbConnectionState.Error ->
            stringResource(R.string.adb_error_short) to MaterialTheme.colorScheme.error
    }

    val errorStatus = (state.connectionState as? AdbConnectionState.Error)?.let { error ->
        stringResource(R.string.adb_error, error.message)
    }
    val status = CodecFixScreenRules.headerStatus(state.status) ?: errorStatus
    // Collapse again whenever a new status arrives so the pinned header stays compact.
    var expanded by rememberSaveable(status) { mutableStateOf(false) }
    var overflowing by remember(status) { mutableStateOf(false) }
    val busyDescription = stringResource(R.string.status_busy)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                shape = RoundedCornerShape(CONTROL_CORNER),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onOpenSettings
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(14.dp)
                                .semantics { contentDescription = busyDescription },
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
        }

        status?.let { text ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CONTROL_CORNER))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (expanded) {
                    Text(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        modifier = Modifier
                            .weight(1f)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { overflowing = it.hasVisualOverflow }
                    )
                }
                if (expanded || overflowing) {
                    Text(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { expanded = !expanded }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        text = stringResource(
                            if (expanded) R.string.status_show_less else R.string.status_show_more
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(
    state: CodecFixScreenState,
    onVariantSelected: (HevcCodecFixVariant) -> Unit,
    onApply: () -> Unit,
    onRefresh: () -> Unit,
    onAutoApplyCodecFixChange: (Boolean) -> Unit,
    onOpenConnection: () -> Unit
) {
    Section(title = stringResource(R.string.section_profile)) {
        Text(
            text = stringResource(
                R.string.current_variant,
                state.currentVariant?.title ?: stringResource(R.string.variant_unknown)
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        HevcCodecFixVariant.USER_VISIBLE.forEachIndexed { index, variant ->
            if (index > 0 && variant.experimental &&
                !HevcCodecFixVariant.USER_VISIBLE[index - 1].experimental
            ) {
                SectionDivider()
                Text(
                    text = stringResource(R.string.experimental_profiles_separator),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            VariantButton(
                variant = variant,
                selected = state.selectedVariant == variant,
                enabled = !state.isBusy,
                onClick = { onVariantSelected(variant) }
            )
        }

        CodecFixScreenRules.profileConnectionHint(state.adbEnabled, state.connectionState)
            ?.let { hint ->
                ConnectionHintRow(hint = hint, onOpenConnection = onOpenConnection)
            }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_apply),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onApply
            )
            SecondaryActionButton(
                text = stringResource(R.string.action_check),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onRefresh
            )
        }

        SectionDivider()
        SwitchSettingRow(
            title = stringResource(R.string.auto_codecfix),
            description = stringResource(
                R.string.selected_auto_variant,
                state.effectiveAutoApplyVariant.title
            ),
            checked = state.autoApplyCodecFix,
            enabled = (state.adbEnabled || state.autoApplyCodecFix) && !state.isBusy,
            onCheckedChange = onAutoApplyCodecFixChange
        )
    }
}

@Composable
private fun AotTab(
    state: CodecFixScreenState,
    onOpened: () -> Unit,
    onRefresh: () -> Unit,
    onCompileOutdated: () -> Unit,
    onCompilePackage: (AotPackage) -> Unit,
    onPickApps: () -> Unit,
    onAutoAotCompileChange: (Boolean) -> Unit,
    onOpenConnection: () -> Unit
) {
    LaunchedEffect(Unit) { onOpened() }
    val statuses = state.aotStatuses?.associateBy { it.pkg.packageName }.orEmpty()
    val actionsEnabled = state.adbEnabled && !state.isBusy

    Section(
        title = stringResource(R.string.section_aot),
        subtitle = stringResource(R.string.aot_description)
    ) {
        CodecFixScreenRules.profileConnectionHint(state.adbEnabled, state.connectionState)
            ?.let { hint ->
                ConnectionHintRow(hint = hint, onOpenConnection = onOpenConnection)
            }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryActionButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.action_aot_compile_outdated),
                enabled = actionsEnabled,
                onClick = onCompileOutdated
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryActionButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.action_check),
                    enabled = actionsEnabled,
                    onClick = onRefresh
                )
                SecondaryActionButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.action_aot_pick_apps),
                    enabled = !state.isBusy,
                    onClick = onPickApps
                )
            }
        }

        SectionDivider()
        SwitchSettingRow(
            title = stringResource(R.string.auto_aot),
            description = stringResource(R.string.auto_aot_description),
            checked = state.autoAotCompile,
            enabled = (state.adbEnabled || state.autoAotCompile) && !state.isBusy,
            onCheckedChange = onAutoAotCompileChange
        )

        state.aotPackages.forEach { pkg ->
            SectionDivider()
            AotPackageRow(
                pkg = pkg,
                status = statuses[pkg.packageName],
                enabled = actionsEnabled,
                onCompile = { onCompilePackage(pkg) }
            )
        }
    }
}

@Composable
private fun AotPackageRow(
    pkg: AotPackage,
    status: AotPackageStatus?,
    enabled: Boolean,
    onCompile: () -> Unit
) {
    val (stateText, stateColor) = when (status?.state) {
        null -> stringResource(R.string.aot_state_unchecked) to
            MaterialTheme.colorScheme.onSurfaceVariant
        AotCompileState.COMPILED -> stringResource(R.string.aot_state_compiled) to
            MaterialTheme.colorScheme.primary
        AotCompileState.NOT_COMPILED -> stringResource(
            R.string.aot_state_not_compiled,
            status.filters.joinToString()
        ) to MaterialTheme.colorScheme.error
        AotCompileState.DEBUGGABLE -> stringResource(
            R.string.aot_state_debuggable,
            status.filters.joinToString()
        ) to MaterialTheme.colorScheme.outline
        AotCompileState.NOT_INSTALLED -> stringResource(R.string.aot_state_not_installed) to
            MaterialTheme.colorScheme.outline
        AotCompileState.UNKNOWN -> stringResource(R.string.aot_state_unknown) to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = pkg.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (AotCatalog.isCatalogPackage(pkg.packageName)) {
                    pkg.packageName
                } else {
                    stringResource(R.string.aot_custom_label) + " · " + pkg.packageName
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stateText,
                style = MaterialTheme.typography.bodySmall,
                color = stateColor
            )
        }
        SecondaryActionButton(
            text = stringResource(R.string.action_aot_compile),
            enabled = enabled && status?.state != AotCompileState.NOT_INSTALLED &&
                status?.state != AotCompileState.DEBUGGABLE,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            onClick = onCompile
        )
    }
}

class AotPickerEvents(
    val onOpen: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onShowSystemChange: (Boolean) -> Unit,
    val onToggle: (String) -> Unit,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit
)

@Composable
private fun AotPickerDialog(picker: AotPickerState, events: AotPickerEvents) {
    val entries = remember(picker) { picker.entries }
    AlertDialog(
        onDismissRequest = events.onDismiss,
        title = { Text(stringResource(R.string.aot_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = picker.query,
                    onValueChange = events.onQueryChange,
                    singleLine = true,
                    shape = RoundedCornerShape(CONTROL_CORNER),
                    label = { Text(stringResource(R.string.aot_picker_search)) }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CONTROL_CORNER))
                        .toggleable(
                            value = picker.showSystem,
                            role = Role.Checkbox,
                            onValueChange = events.onShowSystemChange
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = picker.showSystem, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.aot_picker_show_system),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.aot_picker_selected, picker.selected.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SectionDivider()
                when {
                    entries == null -> Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.aot_picker_loading),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    entries.isEmpty() -> Text(
                        modifier = Modifier.padding(vertical = 16.dp),
                        text = stringResource(R.string.aot_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(entries, key = InstalledApp::packageName) { app ->
                            AotPickerRow(
                                app = app,
                                checked = app.packageName in picker.selected,
                                onToggle = { events.onToggle(app.packageName) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = events.onConfirm) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = events.onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(CARD_CORNER)
    )
}

@Composable
private fun AotPickerRow(app: InstalledApp, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CONTROL_CORNER))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BluetoothTab(
    state: CodecFixScreenState,
    onOpened: () -> Unit,
    onRefresh: () -> Unit,
    onRunManual: () -> Unit,
    onAutoBtFallbackChange: (Boolean) -> Unit,
    onOpenConnection: () -> Unit
) {
    LaunchedEffect(Unit) { onOpened() }
    val actionsEnabled = state.adbEnabled && !state.isBusy

    Section(
        title = stringResource(R.string.section_bt_fallback),
        subtitle = stringResource(R.string.bt_fallback_description)
    ) {
        CodecFixScreenRules.profileConnectionHint(state.adbEnabled, state.connectionState)
            ?.let { hint ->
                ConnectionHintRow(hint = hint, onOpenConnection = onOpenConnection)
            }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_bt_fallback_run),
                enabled = actionsEnabled,
                onClick = onRunManual
            )
            SecondaryActionButton(
                text = stringResource(R.string.action_check),
                enabled = actionsEnabled,
                onClick = onRefresh
            )
        }

        SectionDivider()
        SwitchSettingRow(
            title = stringResource(R.string.auto_bt_fallback),
            description = stringResource(R.string.auto_bt_fallback_description),
            checked = state.autoBtFallback,
            enabled = (state.adbEnabled || state.autoBtFallback) && !state.isBusy,
            onCheckedChange = onAutoBtFallbackChange
        )
    }

    Section(title = stringResource(R.string.section_bt_diagnostics)) {
        val bt = state.btStatus
        val unchecked = stringResource(R.string.bt_diag_unchecked)
        val empty = stringResource(R.string.bt_diag_empty)

        val disconnectText = when {
            bt == null || !bt.commandSuccess -> unchecked
            bt.carplayDisconnectAddress != null -> stringResource(
                R.string.bt_diag_carplay_disconnect_blocked,
                bt.carplayDisconnectAddress
            )
            else -> stringResource(R.string.bt_diag_carplay_disconnect_clear)
        }
        val disconnectColor = when {
            bt != null && bt.commandSuccess && bt.isCarplayLockPresent ->
                MaterialTheme.colorScheme.error
            bt != null && bt.commandSuccess -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        BtDiagnosticRow(
            label = stringResource(R.string.bt_diag_carplay_disconnect_title),
            technicalKey = stringResource(R.string.bt_diag_carplay_disconnect_label),
            value = disconnectText,
            valueColor = disconnectColor
        )
        SectionDivider()

        BtDiagnosticRow(
            label = stringResource(R.string.bt_diag_device_address_title),
            technicalKey = stringResource(R.string.bt_diag_device_address_label),
            value = when {
                bt == null || !bt.commandSuccess -> unchecked
                bt.deviceAddressList.isNullOrBlank() -> empty
                else -> bt.deviceAddressList
            }
        )
        SectionDivider()

        val carplayPropText = when {
            bt == null || !bt.commandSuccess -> unchecked
            bt.carplayStatusProp == "1" -> stringResource(R.string.bt_diag_carplay_status_active)
            bt.carplayStatusProp == "0" -> stringResource(R.string.bt_diag_carplay_status_inactive)
            bt.carplayStatusProp.isNullOrBlank() -> empty
            else -> bt.carplayStatusProp
        }
        BtDiagnosticRow(
            label = stringResource(R.string.bt_diag_carplay_status_title),
            technicalKey = stringResource(R.string.bt_diag_carplay_status_label),
            value = carplayPropText,
            valueColor = if (bt?.isCarplayActive == true) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        SectionDivider()

        val btStateText = if (bt == null || !bt.commandSuccess) {
            unchecked
        } else {
            val adapterText = when (bt.btAdapterState) {
                BtAdapterState.ON -> stringResource(R.string.bt_diag_bt_adapter_on)
                BtAdapterState.OFF -> stringResource(R.string.bt_diag_bt_adapter_off)
                BtAdapterState.TURNING_ON -> stringResource(R.string.bt_diag_bt_adapter_turning_on)
                BtAdapterState.TURNING_OFF -> stringResource(R.string.bt_diag_bt_adapter_turning_off)
                BtAdapterState.UNKNOWN -> stringResource(R.string.bt_diag_bt_adapter_unknown)
            }
            val connText = when (bt.btConnectionState) {
                BtConnectionState.DISCONNECTED -> stringResource(R.string.bt_diag_bt_conn_disconnected)
                BtConnectionState.CONNECTING -> stringResource(R.string.bt_diag_bt_conn_connecting)
                BtConnectionState.CONNECTED -> stringResource(R.string.bt_diag_bt_conn_connected)
                BtConnectionState.DISCONNECTING -> stringResource(R.string.bt_diag_bt_conn_disconnecting)
                BtConnectionState.UNKNOWN -> stringResource(R.string.bt_diag_bt_conn_unknown)
            }
            val serviceText = stringResource(
                if (bt.bluetoothServiceRunning) {
                    R.string.bt_diag_service_running
                } else {
                    R.string.bt_diag_service_stopped
                }
            )
            buildList {
                add("$adapterText · $connText")
                add(serviceText)
                if (bt.isConnectingProp == true) {
                    add(stringResource(R.string.bt_diag_is_connecting))
                }
            }.joinToString("\n")
        }
        BtDiagnosticRow(
            label = stringResource(R.string.bt_diag_bt_state_label),
            value = btStateText
        )
        SectionDivider()

        val lastRun = state.btLastRun
        val lastRunText = if (lastRun == null) {
            stringResource(R.string.bt_diag_last_run_never)
        } else {
            val timeText = remember(lastRun.timestampMs) {
                SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())
                    .format(Date(lastRun.timestampMs))
            }
            val triggerText = stringResource(
                when (lastRun.trigger) {
                    BtFallbackTrigger.MANUAL -> R.string.bt_fallback_trigger_manual
                    BtFallbackTrigger.BOOT -> R.string.bt_fallback_trigger_boot
                    BtFallbackTrigger.WAKEUP -> R.string.bt_fallback_trigger_wakeup
                    BtFallbackTrigger.CARPLAY_DISCONNECTED ->
                        R.string.bt_fallback_trigger_carplay_disconnected
                }
            )
            val outcomeText = stringResource(
                when (lastRun.outcome) {
                    BtFallbackOutcome.APPLIED -> R.string.bt_fallback_outcome_applied
                    BtFallbackOutcome.SKIPPED_CARPLAY_ACTIVE ->
                        R.string.bt_fallback_outcome_skipped_carplay
                    BtFallbackOutcome.SKIPPED_BT_DISABLED ->
                        R.string.bt_fallback_outcome_skipped_bt_disabled
                    BtFallbackOutcome.SKIPPED_BT_ALREADY_CONNECTED ->
                        R.string.bt_fallback_outcome_skipped_bt_connected
                    BtFallbackOutcome.SKIPPED_NOT_BLOCKED ->
                        R.string.bt_fallback_outcome_skipped_not_blocked
                    BtFallbackOutcome.SKIPPED_LOOP_GUARD ->
                        R.string.bt_fallback_outcome_skipped_loop_guard
                    BtFallbackOutcome.FAILED -> R.string.bt_fallback_outcome_failed
                }
            )
            buildList {
                add("$timeText ($triggerText)")
                add(outcomeText)
                if (lastRun.detail.isNotBlank()) add(lastRun.detail)
            }.joinToString("\n")
        }
        BtDiagnosticRow(
            label = stringResource(R.string.bt_diag_last_run_label),
            value = lastRunText,
            valueColor = when (lastRun?.outcome) {
                BtFallbackOutcome.APPLIED -> MaterialTheme.colorScheme.primary
                BtFallbackOutcome.FAILED -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun BtDiagnosticRow(
    label: String,
    value: String,
    technicalKey: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (technicalKey != null) {
            Text(
                text = technicalKey,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor
        )
    }
}

@Composable
private fun ConnectionHintRow(
    hint: ProfileConnectionHint,
    onOpenConnection: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CONTROL_CORNER))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(hint.messageRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onOpenConnection) {
            Text(
                text = stringResource(R.string.action_open_connection),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SettingsTab(
    state: CodecFixScreenState,
    isWide: Boolean,
    onAdbEnabledChange: (Boolean) -> Unit,
    onHostChange: (String) -> Unit,
    onAdbModeChange: (AdbEndpointMode) -> Unit,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onAutoApplyDelayChange: (String) -> Unit,
    onAutoDisableHotspotChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onErrorNotificationsChange: (Boolean) -> Unit,
    onPreflight: () -> Unit,
    onDiagnostics: () -> Unit,
    onExportAnalysis: () -> Unit,
    onSkipCompatibilityCheckChange: (Boolean) -> Unit,
    onLoadCodecs: () -> Unit,
    onHideCodecs: () -> Unit,
    onCodecHardwareChange: (Boolean) -> Unit,
    onCodecSoftwareChange: (Boolean) -> Unit,
    onCodecAudioChange: (Boolean) -> Unit,
    onCodecVideoChange: (Boolean) -> Unit
) {
    ConnectionSection(
        state = state,
        isWide = isWide,
        onAdbEnabledChange = onAdbEnabledChange,
        onHostChange = onHostChange,
        onAdbModeChange = onAdbModeChange,
        onPortChange = onPortChange,
        onConnect = onConnect,
        onDisconnect = onDisconnect
    )

    AutostartSection(
        state = state,
        onAutoApplyDelayChange = onAutoApplyDelayChange,
        onAutoDisableHotspotChange = onAutoDisableHotspotChange,
        onOpenAccessibilitySettings = onOpenAccessibilitySettings
    )

    Section(title = stringResource(R.string.section_notifications)) {
        SwitchSettingRow(
            title = stringResource(R.string.error_notifications),
            description = stringResource(R.string.error_notifications_description),
            checked = state.errorNotificationsEnabled,
            enabled = !state.isBusy,
            onCheckedChange = onErrorNotificationsChange
        )
    }

    Section(
        title = stringResource(R.string.section_device_checks),
        subtitle = stringResource(R.string.device_checks_description)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_run_preflight),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onPreflight
            )
            SecondaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_run_diagnostics),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onDiagnostics
            )
        }
        SecondaryActionButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.action_export_analysis),
            enabled = state.adbEnabled && !state.isBusy,
            onClick = onExportAnalysis
        )
    }

    CodecListSection(
        state = state,
        onLoadCodecs = onLoadCodecs,
        onHideCodecs = onHideCodecs,
        onCodecHardwareChange = onCodecHardwareChange,
        onCodecSoftwareChange = onCodecSoftwareChange,
        onCodecAudioChange = onCodecAudioChange,
        onCodecVideoChange = onCodecVideoChange
    )

    Section(
        title = stringResource(R.string.section_danger_zone),
        titleColor = MaterialTheme.colorScheme.error,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f))
    ) {
        SwitchSettingRow(
            title = stringResource(R.string.unsafe_mode),
            description = stringResource(R.string.unsafe_mode_description),
            checked = state.skipCompatibilityCheck,
            enabled = !state.isBusy,
            onCheckedChange = onSkipCompatibilityCheckChange
        )
    }
}

@Composable
private fun SystemStateTab(
    state: CodecFixScreenState,
    onSave: () -> Unit,
    onRestore: () -> Unit,
    onOpenConnection: () -> Unit
) {
    val snapshot = state.savedSystemSnapshot
    val diff = state.systemStateDiff
    Section(
        title = stringResource(R.string.section_stealth_snapshot),
        subtitle = stringResource(R.string.stealth_snapshot_description)
    ) {
        CodecFixScreenRules.profileConnectionHint(state.adbEnabled, state.connectionState)
            ?.let { hint ->
                ConnectionHintRow(hint = hint, onOpenConnection = onOpenConnection)
            }
        if (snapshot == null) {
            Text(
                text = stringResource(R.string.stealth_snapshot_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val homeLabel = snapshot.homeComponent?.let(SystemStateParser::packageOf)
                ?: stringResource(R.string.stealth_snapshot_home_unknown)
            Text(
                text = stringResource(
                    R.string.stealth_snapshot_summary,
                    snapshot.accessibilityServices.size,
                    snapshot.notificationListeners.size,
                    homeLabel
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (diff != null) {
                val diffText = if (!diff.hasChanges) {
                    stringResource(R.string.stealth_snapshot_diff_ok)
                } else {
                    val parts = buildList {
                        if (diff.homeChanged) add(stringResource(R.string.stealth_snapshot_diff_home))
                        if (diff.missingAccessibility.isNotEmpty()) {
                            add(stringResource(R.string.stealth_snapshot_diff_a11y, diff.missingAccessibility.size))
                        }
                        if (diff.missingNotificationListeners.isNotEmpty()) {
                            add(stringResource(R.string.stealth_snapshot_diff_notif, diff.missingNotificationListeners.size))
                        }
                    }
                    stringResource(R.string.stealth_snapshot_diff_missing, parts.joinToString(", "))
                }
                Text(
                    text = diffText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (diff.hasChanges) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_snapshot_save),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onSave
            )
            PrimaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_snapshot_restore),
                enabled = state.adbEnabled && !state.isBusy && snapshot != null,
                onClick = onRestore
            )
        }
    }

    if (snapshot != null) {
        val missingA11y = diff?.missingAccessibility.orEmpty().toSet()
        val missingNotif = diff?.missingNotificationListeners.orEmpty().toSet()
        Section(title = stringResource(R.string.stealth_snapshot_details_title)) {
            SnapshotDetailRow(
                label = stringResource(R.string.stealth_snapshot_home_label),
                items = listOfNotNull(snapshot.homeComponent),
                missing = if (diff?.homeChanged == true && snapshot.homeComponent != null) {
                    setOf(snapshot.homeComponent)
                } else {
                    emptySet()
                }
            )
            SectionDivider()
            SnapshotDetailRow(
                label = stringResource(R.string.stealth_snapshot_a11y_label),
                items = snapshot.accessibilityServices,
                missing = missingA11y
            )
            SectionDivider()
            SnapshotDetailRow(
                label = stringResource(R.string.stealth_snapshot_notif_label),
                items = snapshot.notificationListeners,
                missing = missingNotif
            )
        }
    }
}

@Composable
private fun SnapshotDetailRow(
    label: String,
    items: List<String>,
    missing: Set<String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.stealth_snapshot_list_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val missingTag = stringResource(R.string.stealth_snapshot_item_missing)
            items.forEach { component ->
                val isMissing = component in missing
                val shortName = formatSnapshotComponent(component)
                Text(
                    text = if (isMissing) "$shortName — $missingTag" else shortName,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isMissing) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

private fun formatSnapshotComponent(component: String): String {
    val pkg = SystemStateParser.packageOf(component)
    val cls = component.substringAfter('/', "").substringAfterLast('.')
    return if (cls.isNotEmpty()) "$pkg ($cls)" else pkg
}

@Composable
private fun ConnectionSection(
    state: CodecFixScreenState,
    isWide: Boolean,
    onAdbEnabledChange: (Boolean) -> Unit,
    onHostChange: (String) -> Unit,
    onAdbModeChange: (AdbEndpointMode) -> Unit,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Section(title = stringResource(R.string.section_adb)) {
        SwitchSettingRow(
            title = stringResource(R.string.adb_helper),
            description = stringResource(R.string.adb_helper_description),
            checked = state.adbEnabled,
            enabled = !state.isBusy,
            onCheckedChange = onAdbEnabledChange
        )

        AdbModeSelector(
            selected = state.adbMode,
            enabled = !state.isBusy,
            onSelected = onAdbModeChange
        )

        val hostField: @Composable (Modifier) -> Unit = { modifier ->
            OutlinedTextField(
                modifier = modifier,
                value = state.adbHostText,
                onValueChange = onHostChange,
                enabled = !state.isBusy,
                label = { Text(stringResource(R.string.adb_host)) },
                supportingText = { Text(stringResource(R.string.adb_host_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(CONTROL_CORNER),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
            )
        }
        val portField: @Composable (Modifier) -> Unit = { modifier ->
            OutlinedTextField(
                modifier = modifier,
                value = state.adbPortText,
                onValueChange = onPortChange,
                enabled = !state.isBusy,
                label = { Text(stringResource(R.string.adb_port)) },
                supportingText = if (state.adbMode == AdbEndpointMode.TELNET) {
                    { Text(stringResource(R.string.adb_port_telnet)) }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(CONTROL_CORNER),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                hostField(Modifier.weight(2f))
                portField(Modifier.weight(1f))
            }
        } else {
            hostField(Modifier.fillMaxWidth())
            portField(Modifier.fillMaxWidth())
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryActionButton(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.action_connect),
                enabled = state.adbEnabled && !state.isBusy,
                onClick = onConnect
            )
            SecondaryActionButton(
                text = stringResource(R.string.action_disconnect),
                enabled = !state.isBusy,
                onClick = onDisconnect
            )
        }
    }
}

@Composable
private fun AutostartSection(
    state: CodecFixScreenState,
    onAutoApplyDelayChange: (String) -> Unit,
    onAutoDisableHotspotChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val activeItems = buildList {
        if (state.autoApplyCodecFix) add(stringResource(R.string.tab_profile))
        if (state.autoAotCompile) add(stringResource(R.string.tab_aot))
        if (state.autoBtFallback) add(stringResource(R.string.tab_bluetooth))
        if (state.autoDisableHotspot) add(stringResource(R.string.autostart_item_hotspot))
    }
    val summary = if (activeItems.isEmpty()) {
        stringResource(R.string.autostart_active_none)
    } else {
        stringResource(R.string.autostart_active_summary, activeItems.joinToString(", "))
    }

    Section(
        title = stringResource(R.string.section_auto_apply),
        subtitle = summary
    ) {
        SwitchSettingRow(
            title = stringResource(R.string.auto_disable_hotspot),
            description = stringResource(R.string.auto_disable_hotspot_description),
            checked = state.autoDisableHotspot,
            enabled = (state.adbEnabled || state.autoDisableHotspot) && !state.isBusy,
            onCheckedChange = onAutoDisableHotspotChange
        )
        SectionDivider()

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.autoApplyDelayText,
            onValueChange = onAutoApplyDelayChange,
            enabled = !state.isBusy,
            isError = !state.isAutoApplyDelayValid,
            label = { Text(stringResource(R.string.auto_apply_delay)) },
            supportingText = {
                Text(
                    stringResource(
                        if (state.isAutoApplyDelayValid) {
                            R.string.auto_apply_delay_description
                        } else {
                            R.string.auto_apply_delay_invalid
                        }
                    )
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(CONTROL_CORNER),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Text(
            text = stringResource(R.string.auto_apply_accessibility_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SecondaryActionButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.open_accessibility_settings),
            enabled = !state.isBusy,
            onClick = onOpenAccessibilitySettings
        )
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CONTROL_CORNER))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null
        )
    }
}

@Composable
private fun AdbModeSelector(
    selected: AdbEndpointMode,
    enabled: Boolean,
    onSelected: (AdbEndpointMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            AdbEndpointMode.ATLAS,
            AdbEndpointMode.PREFACE,
            AdbEndpointMode.CUSTOM,
            AdbEndpointMode.TELNET
        ).forEach { mode ->
            AdbModeButton(
                modifier = Modifier.weight(1f),
                mode = mode,
                selected = selected == mode,
                enabled = enabled,
                onClick = onSelected
            )
        }
    }
}

@Composable
private fun AdbModeButton(
    modifier: Modifier,
    mode: AdbEndpointMode,
    selected: Boolean,
    enabled: Boolean,
    onClick: (AdbEndpointMode) -> Unit
) {
    val title = when (mode) {
        AdbEndpointMode.ATLAS -> stringResource(R.string.adb_mode_atlas)
        AdbEndpointMode.PREFACE -> stringResource(R.string.adb_mode_preface)
        AdbEndpointMode.CUSTOM -> stringResource(R.string.adb_mode_custom)
        AdbEndpointMode.TELNET -> stringResource(R.string.adb_mode_telnet)
    }
    val padding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
    if (selected) {
        Button(
            modifier = modifier,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(CONTROL_CORNER),
            contentPadding = padding,
            onClick = { onClick(mode) }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            modifier = modifier,
            enabled = enabled,
            shape = RoundedCornerShape(CONTROL_CORNER),
            contentPadding = padding,
            onClick = { onClick(mode) }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CodecListSection(
    state: CodecFixScreenState,
    onLoadCodecs: () -> Unit,
    onHideCodecs: () -> Unit,
    onCodecHardwareChange: (Boolean) -> Unit,
    onCodecSoftwareChange: (Boolean) -> Unit,
    onCodecAudioChange: (Boolean) -> Unit,
    onCodecVideoChange: (Boolean) -> Unit
) {
    val filteredCodecs = state.codecs.filter { codec ->
        val accelerationVisible = when (codec.acceleration) {
            CodecAcceleration.HARDWARE -> state.showHardwareCodecs
            CodecAcceleration.SOFTWARE -> state.showSoftwareCodecs
            CodecAcceleration.UNKNOWN -> state.showHardwareCodecs && state.showSoftwareCodecs
        }
        val audioVisible = state.showAudioCodecs && codec.supportedTypes.any { it.startsWith("audio/") }
        val videoVisible = state.showVideoCodecs && codec.supportedTypes.any { it.startsWith("video/") }
        accelerationVisible && (audioVisible || videoVisible)
    }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    Section(title = stringResource(R.string.section_codecs)) {
        if (state.isCodecListVisible) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SecondaryActionButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(
                        if (state.isCodecListLoading) R.string.collecting_short else R.string.show_codecs
                    ),
                    enabled = !state.isCodecListLoading,
                    onClick = onLoadCodecs
                )
                SecondaryActionButton(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.hide_codecs),
                    enabled = !state.isCodecListLoading,
                    onClick = onHideCodecs
                )
            }
        } else {
            SecondaryActionButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(
                    if (state.isCodecListLoading) R.string.collecting_short else R.string.show_codecs
                ),
                enabled = !state.isCodecListLoading,
                onClick = onLoadCodecs
            )
        }

        if (state.isCodecListVisible) {
            state.codecListStatus?.takeIf { it.isNotBlank() }?.let { status ->
                Text(
                    text = stringResource(R.string.codecs_shown, status, filteredCodecs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.codec_filters),
                    style = MaterialTheme.typography.titleSmall
                )
                TextButton(onClick = { filtersExpanded = !filtersExpanded }) {
                    Text(
                        stringResource(
                            if (filtersExpanded) R.string.codec_filters_hide else R.string.codec_filters_show
                        )
                    )
                }
            }

            if (filtersExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilterSwitchRow(
                            modifier = Modifier.weight(1f),
                            title = stringResource(R.string.filter_hardware),
                            checked = state.showHardwareCodecs,
                            onCheckedChange = onCodecHardwareChange
                        )
                        FilterSwitchRow(
                            modifier = Modifier.weight(1f),
                            title = stringResource(R.string.filter_software),
                            checked = state.showSoftwareCodecs,
                            onCheckedChange = onCodecSoftwareChange
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FilterSwitchRow(
                            modifier = Modifier.weight(1f),
                            title = stringResource(R.string.filter_video),
                            checked = state.showVideoCodecs,
                            onCheckedChange = onCodecVideoChange
                        )
                        FilterSwitchRow(
                            modifier = Modifier.weight(1f),
                            title = stringResource(R.string.filter_audio),
                            checked = state.showAudioCodecs,
                            onCheckedChange = onCodecAudioChange
                        )
                    }
                }
            }

            filteredCodecs.forEach { codec ->
                SectionDivider()
                CodecRow(codec)
            }
        }
    }
}

@Composable
private fun FilterSwitchRow(
    modifier: Modifier = Modifier,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(CONTROL_CORNER))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
private fun CodecRow(codec: AvailableCodec) {
    val role = stringResource(if (codec.isEncoder) R.string.codec_encoder else R.string.codec_decoder)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = codec.name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "${stringResource(codec.primaryKind.titleRes)} · " +
                "${stringResource(codec.acceleration.titleRes)} · $role",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = codec.supportedTypes.joinToString(", "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun PrimaryActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding
) {
    Button(
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        shape = RoundedCornerShape(CONTROL_CORNER),
        contentPadding = contentPadding,
        onClick = onClick
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SecondaryActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding
) {
    OutlinedButton(
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(CONTROL_CORNER),
        contentPadding = contentPadding,
        onClick = onClick
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun Section(
    title: String,
    subtitle: String? = null,
    titleColor: Color = Color.Unspecified,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CARD_CORNER),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = border
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    modifier = Modifier.semantics { heading() },
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.titleMedium
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun VariantButton(
    variant: HevcCodecFixVariant,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = if (selected) {
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    } else {
        ButtonDefaults.outlinedButtonColors()
    }

    OutlinedButton(
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = colors,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(CONTROL_CORNER),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = variant.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(variant.descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
