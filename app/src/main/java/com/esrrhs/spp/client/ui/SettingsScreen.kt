@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.esrrhs.spp.client.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.esrrhs.spp.client.BuildConfig
import com.esrrhs.spp.client.R
import com.esrrhs.spp.client.data.AppSettings
import com.esrrhs.spp.client.util.CustomRouteStore
import com.esrrhs.spp.client.util.LanguagePack
import com.esrrhs.spp.client.util.WifiNames
import com.esrrhs.spp.client.vpn.AlwaysOnVpn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    // 系统 BACK 回到主界面，与顶栏返回一致
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            ToggleRow(
                title = stringResource(R.string.setting_boot_title),
                subtitle = stringResource(R.string.setting_boot_subtitle),
                checked = settings.bootStart,
                onCheckedChange = { onChange(settings.copy(bootStart = it)) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_reconnect_title),
                subtitle = stringResource(R.string.setting_reconnect_subtitle),
                checked = settings.autoReconnect,
                onCheckedChange = { onChange(settings.copy(autoReconnect = it)) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_failover_title),
                subtitle = stringResource(R.string.setting_failover_subtitle),
                checked = settings.failover,
                onCheckedChange = { onChange(settings.copy(failover = it)) },
            )
            ToggleRow(
                title = stringResource(R.string.setting_bypass_lan_title),
                subtitle = stringResource(R.string.setting_bypass_lan_subtitle),
                checked = settings.defaultBypassLan,
                onCheckedChange = { onChange(settings.copy(defaultBypassLan = it)) },
            )
            LanguageSection(settings = settings, onChange = onChange)

            DomainDirectSection(settings = settings, onChange = onChange)
            CustomCidrSection()
            TrustedWifiSection(settings = settings, onChange = onChange)
            AlwaysOnCard()
            AboutVersionSection()
            PrivacyPolicyRow()
        }
    }
}

@Composable
private fun AboutVersionSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.setting_about_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VersionInfoRow(
                    label = stringResource(R.string.about_app_version),
                    value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · git ${BuildConfig.GIT_COMMIT_APP}",
                )
                VersionInfoRow(
                    label = stringResource(R.string.about_core_version),
                    value = "git ${BuildConfig.GIT_COMMIT_SPP}",
                )
                VersionInfoRow(
                    label = stringResource(R.string.about_hev_version),
                    value = "git ${BuildConfig.GIT_COMMIT_HEV}",
                )
                VersionInfoRow(
                    label = stringResource(R.string.about_build_time),
                    value = BuildConfig.BUILD_TIME,
                )
            }
        }
    }
}

@Composable
private fun VersionInfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PrivacyPolicyRow() {
    val context = LocalContext.current
    val url = stringResource(R.string.privacy_policy_url)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.privacy_policy_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.privacy_policy_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        ) {
            Text(stringResource(R.string.privacy_policy_title))
        }
    }
}

@Composable
private fun LanguageSection(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loadedPack by remember(settings.languagePackName) {
        mutableStateOf(LanguagePack.load(context))
    }

    val importPackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = readDocumentText(context, uri)
                        ?: error("Cannot read selected file")
                    val fallbackName = queryDisplayName(context, uri)
                        ?.removeSuffix(".json")
                        ?.ifBlank { "Custom" }
                        ?: "Custom"
                    LanguagePack.import(context, raw, fallbackName)
                }
            }
            result.onSuccess { pack ->
                loadedPack = pack
                onChange(settings.copy(languagePackName = pack.name))
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_language_pack_imported, pack.name, pack.strings.size),
                    Toast.LENGTH_LONG,
                ).show()
                findActivity(context)?.recreate()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_language_pack_invalid, err.message ?: ""),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(R.string.setting_language_title), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = stringResource(R.string.setting_language_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = loadedPack?.let {
                stringResource(R.string.language_pack_loaded, it.name, it.strings.size)
            } ?: stringResource(R.string.language_pack_builtin),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { importPackLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            ) {
                Text(stringResource(R.string.action_import_language_pack))
            }
            if (loadedPack != null) {
                TextButton(
                    onClick = {
                        LanguagePack.clear(context)
                        loadedPack = null
                        onChange(settings.copy(languagePackName = ""))
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_language_pack_cleared),
                            Toast.LENGTH_SHORT,
                        ).show()
                        findActivity(context)?.recreate()
                    },
                ) {
                    Text(stringResource(R.string.action_reset_language_pack))
                }
            }
        }
    }
}

@Composable
private fun DomainDirectSection(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importedCount by remember { mutableIntStateOf(CustomRouteStore.loadDomains(context).size) }

    val importDomainsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = readDocumentText(context, uri)
                        ?: error("Cannot read selected file")
                    CustomRouteStore.saveDomains(context, raw)
                }
            }
            result.onSuccess { count ->
                importedCount = count
                val msg = if (count > 0) {
                    context.getString(R.string.toast_domain_list_imported, count)
                } else {
                    context.getString(R.string.toast_domain_list_empty)
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_rule_import_failed, err.message ?: ""),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    ToggleRow(
        title = stringResource(R.string.setting_domain_direct_title),
        subtitle = stringResource(R.string.setting_domain_direct_subtitle),
        checked = settings.domainDirectEnabled,
        onCheckedChange = { onChange(settings.copy(domainDirectEnabled = it)) },
    )
    if (settings.domainDirectEnabled) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (importedCount > 0) {
                    stringResource(R.string.domain_list_status_loaded, importedCount)
                } else {
                    stringResource(R.string.domain_list_status_empty)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { importDomainsLauncher.launch(arrayOf("text/plain", "*/*")) },
                ) {
                    Text(stringResource(R.string.action_import_domain_list))
                }
                if (importedCount > 0) {
                    TextButton(
                        onClick = {
                            CustomRouteStore.clearDomains(context)
                            importedCount = 0
                            Toast.makeText(
                                context,
                                context.getString(R.string.toast_domain_list_cleared),
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }
            OutlinedTextField(
                value = settings.domainDirectRulesText,
                onValueChange = { onChange(settings.copy(domainDirectRulesText = it)) },
                label = { Text(stringResource(R.string.domain_rules_hint)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 8,
            )
        }
    }
}

@Composable
private fun CustomCidrSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cidrs by remember { mutableStateOf(CustomRouteStore.loadCidrs(context)) }

    val importCidrsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = readDocumentText(context, uri)
                        ?: error("Cannot read selected file")
                    CustomRouteStore.saveCidrs(context, raw)
                }
            }
            result.onSuccess { parsed ->
                cidrs = parsed
                val msg = if (!parsed.isEmpty) {
                    context.getString(
                        R.string.toast_cidr_list_imported,
                        parsed.ipv4.size,
                        parsed.ipv6.size,
                    )
                } else {
                    context.getString(R.string.toast_cidr_list_empty)
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_rule_import_failed, err.message ?: ""),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.setting_custom_cidrs_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(R.string.setting_custom_cidrs_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = if (!cidrs.isEmpty) {
                stringResource(R.string.custom_cidrs_status_loaded, cidrs.ipv4.size, cidrs.ipv6.size)
            } else {
                stringResource(R.string.custom_cidrs_status_empty)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { importCidrsLauncher.launch(arrayOf("text/plain", "*/*")) },
            ) {
                Text(stringResource(R.string.action_import_cidr_list))
            }
            if (!cidrs.isEmpty) {
                TextButton(
                    onClick = {
                        CustomRouteStore.clearCidrs(context)
                        cidrs = CustomRouteStore.ParsedCidrs()
                        Toast.makeText(
                            context,
                            context.getString(R.string.toast_cidr_list_cleared),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                ) {
                    Text(stringResource(R.string.action_clear))
                }
            }
        }
    }
}

private fun readDocumentText(context: Context, uri: Uri): String? =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }

private fun queryDisplayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx)
        }
    }
    return uri.lastPathSegment
}

private fun findActivity(context: Context): Activity? {
    var ctx: Context? = context
    while (ctx != null && ctx !is Activity) {
        ctx = (ctx as? ContextWrapper)?.baseContext
    }
    return ctx as? Activity
}

@Composable
private fun TrustedWifiSection(
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
) {
    val context = LocalContext.current
    var newSsid by remember { mutableStateOf("") }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            addCurrentWifi(context, settings, onChange)
        } else {
            Toast
                .makeText(context, context.getString(R.string.toast_location_required), Toast.LENGTH_LONG)
                .show()
        }
    }

    ToggleRow(
        title = stringResource(R.string.setting_trusted_title),
        subtitle = stringResource(R.string.setting_trusted_subtitle),
        checked = settings.trustedWifiEnabled,
        onCheckedChange = { onChange(settings.copy(trustedWifiEnabled = it)) },
    )

    if (settings.trustedWifiEnabled) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newSsid,
                onValueChange = { newSsid = it },
                label = { Text(stringResource(R.string.ssid_field_label)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                val name = newSsid.trim()
                if (name.isNotEmpty()) {
                    onChange(settings.copy(trustedWifiSsids = settings.trustedWifiSsids + name))
                    newSsid = ""
                }
            }) { Text(stringResource(R.string.action_add)) }
        }

        OutlinedButton(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    addCurrentWifi(context, settings, onChange)
                } else {
                    locationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            },
            modifier = Modifier.padding(top = 8.dp),
        ) { Text(stringResource(R.string.action_add_current_wifi)) }

        if (settings.trustedWifiSsids.isEmpty()) {
            Text(
                text = stringResource(R.string.trusted_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                settings.trustedWifiSsids.forEach { ssid ->
                    AssistChip(
                        onClick = {
                            onChange(settings.copy(trustedWifiSsids = settings.trustedWifiSsids - ssid))
                        },
                        label = { Text(stringResource(R.string.trusted_chip_remove, ssid)) },
                    )
                }
            }
        }
    }
}

private fun addCurrentWifi(
    context: Context,
    settings: AppSettings,
    onChange: (AppSettings) -> Unit,
) {
    val ssid = WifiNames.currentSsid(context)
    if (ssid == null) {
        Toast
            .makeText(context, context.getString(R.string.toast_wifi_unavailable), Toast.LENGTH_LONG)
            .show()
    } else {
        onChange(settings.copy(trustedWifiSsids = settings.trustedWifiSsids + ssid))
        Toast
            .makeText(context, context.getString(R.string.toast_wifi_added, ssid), Toast.LENGTH_SHORT)
            .show()
    }
}

/**
 * Always-on VPN 只能由用户在系统设置中开启，App 无权自行切换；
 * 这里给出步骤说明并提供直达入口（部分 ROM 无 VPN 设置页时回退到无线设置）。
 */
@Composable
private fun AlwaysOnCard() {
    val context = LocalContext.current
    // 从系统设置返回后要重读（用户可能刚开/关），用 ON_RESUME 触发刷新而不是只算一次
    var enabled by remember { mutableStateOf<Boolean?>(null) }
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val read = {
            enabled = AlwaysOnVpn.isEnabledFor(
                AlwaysOnVpn.configuredApp(context.contentResolver),
                context.packageName,
            )
        }
        read()
        val owner = view.findViewTreeLifecycleOwner()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) read()
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.alwayson_title),
            style = MaterialTheme.typography.bodyLarge,
        )
        enabled?.let { on ->
            Text(
                text = stringResource(
                    if (on) R.string.alwayson_state_on else R.string.alwayson_state_off,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = if (on) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.alwayson_steps),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { openSystemVpnSettings(context) }) {
            Text(stringResource(R.string.action_open_vpn_settings))
        }
    }
}

private fun openSystemVpnSettings(context: Context) {
    val intent = Intent("android.net.vpn.SETTINGS")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
    } else {
        val fallback = Intent(Settings.ACTION_WIRELESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(fallback) }.onFailure {
            Toast
                .makeText(context, context.getString(R.string.toast_vpn_settings_unavailable), Toast.LENGTH_LONG)
                .show()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
