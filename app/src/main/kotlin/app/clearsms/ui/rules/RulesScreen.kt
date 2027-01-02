package app.clearsms.ui.rules

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleEngine
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.rules.ReadyRules
import app.clearsms.ui.applock.LocalAppLockHandoff
import app.clearsms.ui.components.AppSheet
import app.clearsms.ui.components.AppSwitch
import app.clearsms.ui.components.CompactRow
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.EmptyState
import app.clearsms.ui.components.FactTag
import app.clearsms.ui.components.GroupHeader
import app.clearsms.ui.components.GroupedRow
import app.clearsms.ui.components.SearchField
import app.clearsms.ui.components.SwipeDismissSnackbarHost
import app.clearsms.ui.components.TooltipIconButton
import app.clearsms.ui.components.WIDE_PRESS
import app.clearsms.ui.components.displayName
import app.clearsms.ui.components.movingItem
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.finance.label
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar
import app.clearsms.ui.settings.SettingsItem
import app.clearsms.ui.settings.otpDeleteLabel
import app.clearsms.ui.theme.AppSection
import app.clearsms.ui.theme.BarLabel

/** Rule management: builtin/user groups, enable toggles, SAF import/export, share. */
@Composable
fun RulesScreen(
    onBack: () -> Unit,
    onCreateRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onDuplicateRule: (String) -> Unit,
    /** The page of a setting listed here. */
    onOpenSetting: (SettingsItem) -> Unit,
    viewModel: RulesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val automatic by viewModel.automatic.collectAsStateWithLifecycle()
    val detail by viewModel.ruleDetail.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    val importFailed = stringResource(R.string.rules_import_failed)
    val importSucceeded = stringResource(R.string.rules_import_success)
    val shareSubject = stringResource(R.string.rules_share_subject)
    val deleted = stringResource(R.string.rules_deleted)
    val undo = stringResource(R.string.undo_action)

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val payload = pendingExport
            pendingExport = null
            if (uri != null && payload != null) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
            }
        }
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val text =
                    context.contentResolver
                        .openInputStream(uri)
                        ?.use { it.readBytes().decodeToString() }
                if (text != null) viewModel.import(text)
            }
        }

    val lockHandoff = LocalAppLockHandoff.current
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is RulesEvent.ExportReady -> {
                    pendingExport = event.json
                    lockHandoff.beforePicker()
                    exportLauncher.launch("iris-sms-rules.json")
                }

                is RulesEvent.ShareReady -> {
                    val intent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                            putExtra(Intent.EXTRA_TEXT, event.json)
                        }
                    context.startActivity(Intent.createChooser(intent, shareSubject))
                }

                is RulesEvent.ImportFinished -> {
                    snackbarHostState.showSnackbar(if (event.success) importSucceeded else importFailed)
                }

                is RulesEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(deleted, undo, duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.rule)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            DetailTopBar(
                title = { DetailTitle(stringResource(R.string.rules_title)) },
                onBack = onBack,
                actions = {
                    TooltipIconButton(
                        label = stringResource(R.string.rules_import),
                        onClick = {
                            lockHandoff.beforePicker()
                            importLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        icon = Icons.Outlined.FileDownload,
                    )
                    TooltipIconButton(
                        label = stringResource(R.string.rules_export),
                        onClick = viewModel::export,
                        icon = Icons.Outlined.FileUpload,
                    )
                    TooltipIconButton(
                        label = stringResource(R.string.rules_share),
                        onClick = viewModel::shareWithDeveloper,
                        icon = Icons.Outlined.Share,
                    )
                },
            )
        },
        snackbarHost = { SwipeDismissSnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // Same reasoning as the inbox: Material puts the snackbar above the
            // FAB, so the FAB yields while one is showing to keep it at the
            // bottom rather than floating mid-screen.
            if (snackbarHostState.currentSnackbarData == null) {
                WideButton(label = stringResource(R.string.rules_new_rule), icon = Icons.Outlined.Add, onClick = onCreateRule)
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        var query by rememberSaveable { mutableStateOf("") }
        val shownUserRules = filterRules(state.userRules, query)
        val shownBuiltinRules = filterRules(state.builtinRules, query)
        if (state.loaded && state.builtinRules.isEmpty() && state.userRules.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Outlined.Rule,
                title = stringResource(R.string.rules_empty_title),
                subtitle = stringResource(R.string.rules_empty_subtitle),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Filters both sections live on name or rule id.
            SearchField(
                query = query,
                onQueryChange = { query = it },
                hint = stringResource(R.string.rules_search_hint),
                clearLabel = stringResource(R.string.rules_search_clear),
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
            if (query.isBlank()) {
                Text(
                    text = stringResource(R.string.rules_order_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
            if (state.unreadable > 0) {
                // Legacy parked entries that no longer decode: say so rather
                // than pretend they do not exist (they are skipped, never
                // allowed to take the page down).
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.rules_unreadable_count,
                            state.unreadable,
                            state.unreadable,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            if (query.isNotBlank() && shownUserRules.isEmpty() && shownBuiltinRules.isEmpty()) {
                Text(
                    text = stringResource(R.string.rules_search_empty, query),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // Room for the last row clear of the New rule button.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            ) {
                if (shownUserRules.isNotEmpty()) {
                    item(key = "user_header") {
                        GroupHeader(stringResource(R.string.rules_user_section), movingItem()) { RuleCount(shownUserRules.size) }
                    }
                    items(shownUserRules, key = { "user_${it.id}" }) { rule ->
                        Surface(
                            modifier = movingItem().fillMaxWidth().padding(bottom = 8.dp),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            RuleRow(
                                rule = rule,
                                // A legacy parked rule is not in the database, and a
                                // malformed row has nothing the editor could load.
                                onClick = if (rule.canOpen) ({ onEditRule(rule.id) }) else null,
                                onToggle = { viewModel.setEnabled(rule, it) },
                                onDelete = { viewModel.deleteUserRule(rule.id) },
                            )
                        }
                    }
                }
                if (query.isBlank() && state.loaded) {
                    item(key = "automatic_header") {
                        GroupHeader(stringResource(R.string.rules_automatic), movingItem()) {}
                    }
                    val settings = automaticRows
                    val count = state.readyRules.size + settings.size
                    itemsIndexed(state.readyRules, key = { _, it -> "ready_${it.id}" }) { index, rule ->
                        GroupedRow(index, count, movingItem()) {
                            ReadyRuleRow(rule, onClick = { onEditRule(rule.id) }, onToggle = { viewModel.setReady(rule, it) })
                        }
                    }
                    itemsIndexed(settings, key = { _, it -> "setting_${it.first.name}" }) { index, (item, title) ->
                        GroupedRow(state.readyRules.size + index, count, movingItem()) {
                            SettingRow(title, automaticValue(item, automatic), onClick = { onOpenSetting(item) })
                        }
                    }
                }
                if (shownBuiltinRules.isNotEmpty()) {
                    item(key = "builtin_header") {
                        GroupHeader(stringResource(R.string.rules_builtin_section), movingItem()) { RuleCount(shownBuiltinRules.size) }
                    }
                }
                itemsIndexed(shownBuiltinRules, key = { _, it -> "builtin_${it.id}" }) { index, rule ->
                    GroupedRow(index, shownBuiltinRules.size, movingItem()) {
                        RuleRow(
                            rule = rule,
                            onClick = if (rule.canOpen) ({ viewModel.showDetail(rule.id) }) else null,
                            onToggle = { viewModel.setEnabled(rule, it) },
                            // A bundled row is normally not deletable (the reseed owns
                            // it), but a malformed one is useless until the next
                            // reseed replaces it, and removing it must stay possible.
                            onDelete = if (rule.malformed) ({ viewModel.deleteUserRule(rule.id) }) else null,
                        )
                    }
                }
            }
        }
    }

    detail?.let { rule ->
        RuleDetailDialog(
            detail = rule,
            onDismiss = viewModel::dismissDetail,
            onDuplicate = {
                viewModel.dismissDetail()
                onDuplicateRule(rule.id)
            },
        )
    }
}

/** What Iris does by itself through a setting, in the order the page lists them. */
private val automaticRows =
    listOf(
        SettingsItem.OTP_AUTO_DELETE to R.string.rules_auto_delete_codes,
        SettingsItem.OTP_AUTO_COPY to R.string.rules_auto_copy_codes,
        SettingsItem.BLOCK_LIST to R.string.rules_auto_block,
        SettingsItem.MUTED_SENDERS to R.string.settings_muted_senders,
        SettingsItem.RECYCLE_BIN to R.string.rules_auto_bin,
    )

@Composable
private fun automaticValue(
    item: SettingsItem,
    now: AutomaticSettings,
): String =
    when (item) {
        SettingsItem.OTP_AUTO_DELETE -> otpDeleteLabel(now.deleteCodes)
        SettingsItem.OTP_AUTO_COPY -> stringResource(if (now.copyCodes) R.string.rules_on else R.string.rules_off)
        SettingsItem.BLOCK_LIST -> now.blocked.toString()
        SettingsItem.MUTED_SENDERS -> now.muted.toString()
        else -> if (now.binEmptied) pluralStringResource(R.plurals.rule_days, BIN_DAYS, BIN_DAYS) else stringResource(R.string.rules_off)
    }

private const val BIN_DAYS = 30

@Composable
private fun SettingRow(
    title: Int,
    value: String,
    onClick: () -> Unit,
) {
    CompactRow(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(stringResource(title)) },
        supportingContent = null,
        trailingContent = {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    )
}

@Composable
private fun ReadyRuleRow(
    rule: ReadyRule,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val title = stringResource(if (rule.id == ReadyRules.OLD_SPAM) R.string.rules_old_spam else R.string.rules_old_offers)
    CompactRow(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(title) },
        supportingContent = {
            Text(
                text = pluralStringResource(R.plurals.rules_old_hint, rule.days, rule.days),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            AppSwitch(checked = rule.enabled, onCheckedChange = onToggle, modifier = Modifier.semantics { contentDescription = title })
        },
    )
}

/** A screen's main action, the full width of the page, at the bottom. */
@Composable
internal fun WideButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val page = MaterialTheme.colorScheme.surface
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = source,
        shape = MaterialTheme.shapes.medium,
        // Rows fade out behind the button, down to the screen's edge.
        modifier =
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val fade = 20.dp.toPx()
                    drawRect(
                        brush = Brush.verticalGradient(listOf(page.copy(alpha = 0f), page), startY = -fade, endY = 0f),
                        topLeft = Offset(0f, -fade),
                        size = Size(size.width, size.height + fade + 96.dp.toPx()),
                    )
                }.padding(horizontal = 16.dp)
                // After the fade, which stays still.
                .pressScale(source, WIDE_PRESS)
                .heightIn(min = 52.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(20.dp))
        Text(label, style = BarLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RuleCount(count: Int) {
    Text(
        text = count.toString(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What the rule looks for, in a few words; its name when only a pattern can say it. */
@Composable
private fun ruleTitle(rule: RuleItem): String {
    val condition = rule.condition ?: return rule.name
    return when {
        condition.sender != null -> stringResource(R.string.rules_from_sender, condition.senderName ?: condition.sender)
        condition.words.isNotEmpty() -> stringResource(R.string.rules_says, condition.words.joinToString(", "))
        condition.groups.isNotEmpty() -> groupNames(condition.groups)
        else -> rule.name
    }
}

/** "Offers, Spam" */
@Composable
private fun groupNames(groups: List<String>): String = groups.map { RuleEngine.categoryOf(it).displayName() }.joinToString(", ")

/** The rest of the rule under its [ruleTitle]; null when there is no more to say. */
@Composable
private fun ruleHint(rule: RuleItem): String? {
    val condition = rule.condition ?: return null
    val rest =
        when {
            condition.sender != null && condition.words.isNotEmpty() -> {
                stringResource(R.string.rules_says, condition.words.joinToString(", "))
            }

            !condition.simple -> {
                stringResource(R.string.rules_some_messages)
            }

            condition.sender != null -> {
                stringResource(R.string.rules_any_message)
            }

            condition.words.isNotEmpty() -> {
                stringResource(R.string.rules_any_sender)
            }

            else -> {
                null
            }
        }
    // The title already is the name when there is nothing else to call it by.
    val named = condition.sender != null || condition.words.isNotEmpty()
    val group = condition.groups.takeIf { it.isNotEmpty() && named }?.let { groupNames(it) }
    val name = condition.ownName?.takeIf { named || condition.groups.isNotEmpty() }
    return listOfNotNull(rest, group, name).joinToString(" · ").ifEmpty { null }
}

/** What the rule does, each in the colour of the tab it shows up on. */
@Composable
private fun ruleTags(rule: RuleItem): List<Pair<String, AppSection>> {
    val then = rule.then ?: RuleThen()
    val spend = MerchantCategory.entries.firstOrNull { it.name == then.spendCategory }
    return buildList {
        rule.category?.takeIf { it != RuleAction.KEEP }?.let { add(RuleEngine.categoryOf(it).displayName() to AppSection.INBOX) }
        if (then.addToDue) add(stringResource(R.string.action_add_to_due) to AppSection.ALERTS)
        if (then.notCounted) {
            add(stringResource(R.string.rule_not_counted) to AppSection.FINANCE)
        } else if (spend != null) {
            add(stringResource(spend.label()) to AppSection.FINANCE)
        }
        if (then.notify == RuleThen.NOTIFY_ALWAYS) add(stringResource(R.string.rule_tag_notify) to AppSection.SETTINGS)
        if (then.notify == RuleThen.NOTIFY_NEVER) add(stringResource(R.string.rule_tag_silent) to AppSection.SETTINGS)
        if (then.star) add(stringResource(R.string.action_star) to AppSection.SETTINGS)
        if (then.markRead) add(stringResource(R.string.action_mark_read) to AppSection.SETTINGS)
        if (then.archive) add(stringResource(R.string.action_archive) to AppSection.SETTINGS)
        then.deleteAfterDays?.let { add(pluralStringResource(R.plurals.rule_tag_delete, it, it) to AppSection.SETTINGS) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleRow(
    rule: RuleItem,
    onClick: (() -> Unit)?,
    onToggle: (Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val title = ruleTitle(rule)
    CompactRow(
        // The switch and delete button consume their own taps, so the row
        // click never swallows the toggle.
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        headlineContent = { Text(title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Column(horizontalAlignment = Alignment.Start) {
                ruleHint(rule)?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val does = ruleTags(rule)
                if (does.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) { does.forEach { (text, home) -> FactTag(text, home = home) } }
                }
                if (rule.malformed) {
                    Text(
                        text = stringResource(R.string.rules_row_malformed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TooltipIconButton(
                        label = stringResource(R.string.ui_action_delete),
                        onClick = onDelete,
                        icon = Icons.Outlined.Delete,
                    )
                }
                AppSwitch(
                    checked = rule.enabled,
                    onCheckedChange = onToggle,
                    // Its own tap target, so it carries the row's title.
                    modifier = Modifier.semantics { contentDescription = title },
                )
            }
        },
    )
}

/**
 * Read-only detail for a tapped bundled rule. Bundled rules are never
 * edited in place (the bundled set must stay identical to the shipped
 * asset), so the only action is duplicating into a user-owned copy.
 */
@Composable
private fun RuleDetailDialog(
    detail: RuleDetail,
    onDismiss: () -> Unit,
    onDuplicate: () -> Unit,
) {
    AppSheet(
        onDismissRequest = onDismiss,
        title = detail.name,
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailField(stringResource(R.string.rule_detail_id), detail.id)
                DetailField(stringResource(R.string.rule_detail_priority), detail.priority.toString())
                // The rule stores ids ("important", "bill"); the user reads
                // the same labels the inbox shows for them.
                DetailField(
                    stringResource(R.string.rule_detail_category),
                    listOfNotNull(
                        RuleEngine.categoryOf(detail.category).displayName(),
                        detail.subCategory?.let { RuleEngine.subCategoryOf(it)?.displayName() },
                    ).joinToString(" / "),
                )
                detail.senderPattern?.let { DetailField(stringResource(R.string.rule_detail_sender_pattern), it) }
                detail.bodyPattern?.let { DetailField(stringResource(R.string.rule_detail_body_pattern), it) }
                if (detail.mustContain.isNotEmpty()) {
                    DetailField(stringResource(R.string.rule_detail_must_contain), detail.mustContain.joinToString(", "))
                }
                if (detail.mustNotContain.isNotEmpty()) {
                    DetailField(
                        stringResource(R.string.rule_detail_must_not_contain),
                        detail.mustNotContain.joinToString(", "),
                    )
                }
                if (detail.guardsNone.isNotEmpty()) {
                    DetailField(stringResource(R.string.rule_detail_guards), detail.guardsNone.joinToString(", "))
                }
                if (detail.extract.isNotEmpty()) {
                    DetailField(
                        stringResource(R.string.rule_detail_extract),
                        detail.extract.entries.joinToString("\n") { "${it.key} = ${it.value}" },
                    )
                }
            }
        },
        confirmButton = {
            DialogButton(onClick = onDuplicate) {
                Text(stringResource(R.string.rule_detail_duplicate))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.ui_action_close))
            }
        },
    )
}

@Composable
private fun DetailField(
    label: String,
    value: String,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
    }
}
