package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.BaseCurrency
import com.example.data.model.BrokerAccount
import com.example.data.model.BrokerCatalog
import com.example.data.model.BrokerPreset
import com.example.data.model.BrokerProtocol
import com.example.data.model.TradingEnvironment
import com.example.domain.market.BrokerPingResult
import com.example.ui.components.MetricPair
import com.example.ui.components.PaperModeBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrokersScreen(
    snapshot: TradingSnapshot,
    pingResults: Map<String, BrokerPingResult>,
    testingBrokerId: String?,
    onSetDefault: (BrokerAccount) -> Unit,
    onToggleConnected: (BrokerAccount) -> Unit,
    onTestConnection: (BrokerAccount) -> Unit,
    onDeleteBroker: (BrokerAccount) -> Unit,
    onAddBroker: (
        brokerKey: String,
        displayName: String,
        protocol: BrokerProtocol,
        environment: TradingEnvironment,
        serverHost: String,
        accountNumber: String,
        baseCurrency: BaseCurrency,
        startingBalance: Double,
        leverage: Int,
        commissionPerLot: Double,
        apiToken: String,
        notes: String,
        makeDefault: Boolean,
    ) -> Unit,
    isLocalDemo: Boolean = false,
    onRequestSignIn: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedPresetForSheet by remember { mutableStateOf<BrokerPreset?>(null) }
    var proModalPreset by remember { mutableStateOf<BrokerPreset?>(null) }
    var showProModal by remember { mutableStateOf(false) }

    if (selectedPresetForSheet != null) {
        AddBrokerModalSheet(
            preset = selectedPresetForSheet!!,
            onDismiss = { selectedPresetForSheet = null },
            onSave = { key, name, proto, env, host, acct, curr, bal, lev, comm, token, notes, makeDef ->
                onAddBroker(key, name, proto, env, host, acct, curr, bal, lev, comm, token, notes, makeDef)
                selectedPresetForSheet = null
            },
        )
    }

    if (showProModal) {
        MultiBrokerProSheet(
            requestedBroker = proModalPreset,
            onDismiss = {
                showProModal = false
                proModalPreset = null
            },
            onSelectFreeBroker = { key ->
                showProModal = false
                proModalPreset = null
                selectedPresetForSheet = BrokerCatalog.presetForKey(key)
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Connected Brokers (${snapshot.brokers.size})",
                subtitle = "IC Markets MT5 & JustMarkets MT5 are free · $10.00 min deposit to trade",
                trailing = {
                    Button(
                        onClick = {
                            proModalPreset = null
                            showProModal = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalAmber.copy(alpha = 0.2f),
                            contentColor = SignalAmber,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("add_custom_broker_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Pro Plan")
                    }
                },
            )
        }

        item {
            TerminalCard(borderColor = SignalAmber.copy(alpha = 0.45f), contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("FREE TIER", SignalEmerald, showDot = true)
                            StatusPill("MIN $10 DEPOSIT", SignalAmber)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "IC Markets MT5 & JustMarkets MT5 are included free. Adding any other broker requires Multi-Broker Pro. Accounts need at least $10.00 deposited before trades can start.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            proModalPreset = null
                            showProModal = true
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Upgrade", color = SignalAmber)
                    }
                }
            }
        }

        if (snapshot.brokers.isEmpty()) {
            item {
                TerminalCard {
                    Text("No brokers connected yet. Choose IC Markets or another broker below.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            items(snapshot.brokers, key = { it.id }) { broker ->
                BrokerConnectionCard(
                    broker = broker,
                    pingResult = pingResults[broker.id],
                    isTesting = testingBrokerId == broker.id,
                    canDelete = snapshot.brokers.size > 1,
                    onSetDefault = { onSetDefault(broker) },
                    onToggleConnected = { onToggleConnected(broker) },
                    onTestConnection = { onTestConnection(broker) },
                    onDelete = { onDeleteBroker(broker) },
                )
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Add Another Broker",
                subtitle = "Pre-configured templates for cTrader, MT5 Bridge, REST & custom webhooks",
            )
        }

        items(BrokerCatalog.presets, key = { it.key }) { preset ->
            val accent = Color(preset.accentHex)
            val isPaidLocked = !preset.trustedFreeMt5
            TerminalCard(
                borderColor = if (preset.trustedFreeMt5) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .clickable {
                        if (isPaidLocked) {
                            proModalPreset = preset
                            showProModal = true
                        } else {
                            selectedPresetForSheet = preset
                        }
                    }
                    .testTag("broker_preset_${preset.key}"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = if (isPaidLocked) 0.08f else 0.16f))
                            .border(1.dp, accent.copy(alpha = if (isPaidLocked) 0.2f else 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (preset.trustedFreeMt5) Icons.Rounded.VerifiedUser else Icons.Rounded.AccountBalance,
                            contentDescription = null,
                            tint = if (isPaidLocked) MaterialTheme.colorScheme.onSurfaceVariant else accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            preset.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isPaidLocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (preset.trustedFreeMt5) {
                                StatusPill("TRUSTED MT5 · FREE", SignalEmerald, showDot = true)
                            } else {
                                StatusPill("PRO · PAID", SignalAmber)
                            }
                            StatusPill("1:${preset.defaultLeverage}", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(
                        onClick = {
                            if (isPaidLocked) {
                                proModalPreset = preset
                                showProModal = true
                            } else {
                                selectedPresetForSheet = preset
                            }
                        },
                    ) {
                        Icon(
                            if (isPaidLocked) Icons.Rounded.Lock else Icons.Rounded.Add,
                            contentDescription = if (isPaidLocked) "Upgrade to Pro to add ${preset.name}" else "Add ${preset.name}",
                            tint = if (isPaidLocked) SignalAmber else SignalEmerald,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun BrokerConnectionCard(
    broker: BrokerAccount,
    pingResult: BrokerPingResult?,
    isTesting: Boolean,
    canDelete: Boolean,
    onSetDefault: () -> Unit,
    onToggleConnected: () -> Unit,
    onTestConnection: () -> Unit,
    onDelete: () -> Unit,
) {
    val preset = BrokerCatalog.presetForKey(broker.brokerKey)
    val accent = Color(preset.accentHex)

    TerminalCard(
        borderColor = if (broker.defaultBroker) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = broker.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (broker.defaultBroker) {
                        Spacer(Modifier.width(6.dp))
                        StatusPill("ACTIVE", SignalCyan, showDot = true)
                    }
                }
                Text(
                    text = "${broker.protocolEnum.label} · ${broker.accountNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (broker.environmentEnum == TradingEnvironment.PAPER_DEMO) {
                PaperModeBadge()
            } else {
                StatusPill("LIVE API", SignalEmerald, showDot = true)
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = broker.serverHost,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = accent,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPair("Balance", TradeFormat.currency(broker.balance, broker.currencyEnum.symbol))
            MetricPair("Equity", TradeFormat.currency(broker.equity, broker.currencyEnum.symbol))
            MetricPair("Leverage", "1:${broker.leverage}")
            MetricPair("Comm/Lot", TradeFormat.currency(broker.commissionPerLot))
        }

        if (minOf(broker.balance, broker.equity) < 10.0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Minimum $10.00 deposit required before trades can start on this account.",
                style = MaterialTheme.typography.labelSmall,
                color = SignalAmber,
            )
        }

        if (broker.hasStoredApiToken) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = SignalEmerald, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "API token encrypted in local Android Keystore",
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalEmerald,
                )
            }
        }

        if (pingResult != null) {
            Spacer(Modifier.height(8.dp))
            val pingColor = if (pingResult.reachable) SignalEmerald else SignalAmber
            Text(
                text = pingResult.message,
                style = MaterialTheme.typography.labelSmall,
                color = pingColor,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Enabled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Switch(
                checked = broker.connected,
                onCheckedChange = { onToggleConnected() },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04130D), checkedTrackColor = SignalEmerald),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (!broker.defaultBroker) {
                Button(
                    onClick = onSetDefault,
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCyan.copy(alpha = 0.16f), contentColor = SignalCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Set Active")
                }
            }
            OutlinedButton(
                onClick = onTestConnection,
                enabled = !isTesting,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ping Host")
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete broker", tint = SignalCrimson)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBrokerModalSheet(
    preset: BrokerPreset,
    onDismiss: () -> Unit,
    onSave: (
        brokerKey: String,
        displayName: String,
        protocol: BrokerProtocol,
        environment: TradingEnvironment,
        serverHost: String,
        accountNumber: String,
        baseCurrency: BaseCurrency,
        startingBalance: Double,
        leverage: Int,
        commissionPerLot: Double,
        apiToken: String,
        notes: String,
        makeDefault: Boolean,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayName by remember(preset) { mutableStateOf(preset.name) }
    var protocol by remember(preset) { mutableStateOf(preset.protocol) }
    var environment by remember { mutableStateOf(TradingEnvironment.PAPER_DEMO) }
    var serverHost by remember(preset) { mutableStateOf(preset.demoHost) }
    var accountNumber by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(BaseCurrency.USD) }
    var balanceText by remember { mutableStateOf("10000") }
    var leverageText by remember(preset) { mutableStateOf(preset.defaultLeverage.toString()) }
    var commText by remember(preset) { mutableStateOf(preset.defaultCommission.toString()) }
    var apiToken by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var makeDefault by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Add Broker Connection",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Configure ${preset.name} or any custom cTrader, MT5 Bridge, or REST broker.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Broker Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("broker_name_input"),
            )

            Text("Protocol", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BrokerProtocol.entries.forEach { proto ->
                    FilterChip(
                        selected = protocol == proto,
                        onClick = {
                            protocol = proto
                            serverHost = proto.defaultHost
                        },
                        label = { Text(proto.shortLabel) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Text("Environment", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TradingEnvironment.entries.forEach { env ->
                    FilterChip(
                        selected = environment == env,
                        onClick = {
                            environment = env
                            if (preset.key != "custom") {
                                serverHost = if (env == TradingEnvironment.PAPER_DEMO) preset.demoHost else preset.liveHost
                            }
                        },
                        label = { Text(env.label) },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                }
            }

            OutlinedTextField(
                value = serverHost,
                onValueChange = { serverHost = it },
                label = { Text("Server Host / REST Endpoint") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("broker_host_input"),
            )

            OutlinedTextField(
                value = accountNumber,
                onValueChange = { accountNumber = it },
                label = { Text("Account Number / Login ID") },
                placeholder = { Text("e.g. 5028419 or acct-001") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("broker_account_input"),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Deposit ($ · Min $10)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = leverageText,
                    onValueChange = { leverageText = it },
                    label = { Text("Leverage (1:X)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            val parsedBalance = balanceText.toDoubleOrNull() ?: 0.0
            if (parsedBalance < 10.0) {
                Text(
                    text = "Accounts under $10.00 cannot start trades until at least $10.00 is deposited.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalAmber,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = commText,
                    onValueChange = { commText = it },
                    label = { Text("Comm / Lot ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BaseCurrency.entries.forEach { curr ->
                        FilterChip(
                            selected = currency == curr,
                            onClick = { currency = curr },
                            label = { Text(curr.name) },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = apiToken,
                onValueChange = { apiToken = it },
                label = { Text("API Token (Optional, Stored On-Device Only)") },
                placeholder = { Text("Encrypted via Android Keystore") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Set as active broker", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = makeDefault, onCheckedChange = { makeDefault = it })
            }

            Button(
                onClick = {
                    val safeName = displayName.trim().ifBlank { preset.name }
                    val safeHost = serverHost.trim().ifBlank { protocol.defaultHost }
                    val safeAcct = accountNumber.trim().ifBlank { "ACCT-${(1000..9999).random()}" }
                    val bal = balanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 10000.0
                    val lev = leverageText.toIntOrNull()?.coerceIn(1, 1000) ?: preset.defaultLeverage
                    val comm = commText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: preset.defaultCommission
                    onSave(
                        preset.key,
                        safeName,
                        protocol,
                        environment,
                        safeHost,
                        safeAcct,
                        currency,
                        bal,
                        lev,
                        comm,
                        apiToken,
                        notes,
                        makeDefault,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_broker_button"),
            ) {
                Text("Save Broker Connection", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiBrokerProSheet(
    requestedBroker: BrokerPreset?,
    onDismiss: () -> Unit,
    onSelectFreeBroker: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(22.dp))
                Text(
                    text = "Multi-Broker Pro Required",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = if (requestedBroker != null) {
                    "${requestedBroker.name} is a paid broker connection. Only IC Markets MT5 and JustMarkets MT5 are free trusted logins."
                } else {
                    "Only IC Markets MT5 and JustMarkets MT5 are free trusted logins. Upgrade to Multi-Broker Pro to connect any other broker."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TerminalCard(borderColor = SignalEmerald.copy(alpha = 0.45f), contentPadding = 12.dp) {
                StatusPill("FREE TIER · $0", SignalEmerald, showDot = true)
                Spacer(Modifier.height(6.dp))
                Text("• IC Markets MT5 (Trusted login)", style = MaterialTheme.typography.bodySmall)
                Text("• JustMarkets MT5 (Trusted login)", style = MaterialTheme.typography.bodySmall)
                Text("• Automated risk engine & $10.00 min deposit gate", style = MaterialTheme.typography.bodySmall)
            }

            TerminalCard(borderColor = SignalAmber.copy(alpha = 0.55f), contentPadding = 12.dp) {
                StatusPill("MULTI-BROKER PRO · $19/MO OR $149/YR", SignalAmber, showDot = true)
                Spacer(Modifier.height(6.dp))
                Text("• Pepperstone Razor, OANDA v20 & Eightcap", style = MaterialTheme.typography.bodySmall)
                Text("• Interactive Brokers Client Portal API", style = MaterialTheme.typography.bodySmall)
                Text("• Unlimited custom REST / MT5 / webhook brokers", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Billing is not connected in this build yet. Paid checkout (Google Play Billing) must be linked before other brokers can be unlocked.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalAmber,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSelectFreeBroker("ic_markets") },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("IC Markets Free")
                }
                Button(
                    onClick = { onSelectFreeBroker("just_markets") },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("JustMarkets Free")
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Close")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
