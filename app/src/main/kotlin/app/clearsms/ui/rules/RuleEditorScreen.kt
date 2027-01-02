package app.clearsms.ui.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.repository.RulePreview
import app.clearsms.data.rules.RuleAction
import app.clearsms.data.rules.RuleEngine
import app.clearsms.data.rules.RuleThen
import app.clearsms.domain.model.CurrencyCatalog
import app.clearsms.domain.model.MerchantCategory
import app.clearsms.domain.model.MoneyFormat
import app.clearsms.ui.common.rememberDisplayLocale
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.AppSwitch
import app.clearsms.ui.components.AppTextField
import app.clearsms.ui.components.ChoicePill
import app.clearsms.ui.components.TurningArrow
import app.clearsms.ui.components.Unfold
import app.clearsms.ui.components.displayName
import app.clearsms.ui.finance.label
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar
import app.clearsms.ui.theme.PillLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** When a message is like this, then do that: the one page for making and changing a rule. */
@Composable
fun RuleEditorScreen(
    onBack: () -> Unit,
    viewModel: RuleEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    Scaffold(
        topBar = {
            DetailTopBar(
                title = { DetailTitle(stringResource(if (state.editingId != null) R.string.rule_edit_title else R.string.rules_new_rule)) },
                onBack = onBack,
            )
        },
        floatingActionButton = {
            WideButton(label = stringResource(R.string.action_save), icon = Icons.Outlined.CheckCircle, onClick = viewModel::save)
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        if (!state.ready) return@Scaffold
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val problem = state.problem
            if (state.saveTried && problem != null) ProblemCard(problem)
            WhenCard(state, viewModel)
            ThenCard(state, viewModel)
            state.preview?.let { MatchesCard(it, addsToDue = state.then.addToDue) }
            MoreCard(state, viewModel)
            // Room to scroll the last card clear of the Save button.
            Spacer(Modifier.height(72.dp))
        }
    }
}

@Composable
private fun WhenCard(
    state: RuleEditorUiState,
    viewModel: RuleEditorViewModel,
) {
    EditorCard(stringResource(R.string.rule_when)) {
        if (state.sample.isNotBlank() && state.sender.isNotBlank()) {
            SwitchLine(
                title = stringResource(R.string.rules_from_sender, state.senderName ?: state.sender),
                hint = if (state.fromSender) null else stringResource(R.string.rules_any_sender),
                checked = state.fromSender,
                onChange = viewModel::setFromSender,
            )
            Text(
                text = stringResource(R.string.rule_tap_words),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TappableMessage(state.sample, state.words, viewModel::toggleWord)
        } else {
            if (state.editingId == null) Hint(stringResource(R.string.rule_from_message_hint))
            AppTextField(
                value = state.sender,
                onValueChange = viewModel::setSender,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.rule_sender)) },
                supportingText = { Text(state.senderName ?: stringResource(R.string.rule_sender_hint)) },
                singleLine = true,
            )
            state.senderChoices.forEach { choice ->
                Text(
                    text = if (choice.name == choice.core) choice.name else "${choice.name} (${choice.core})",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setSender(choice.core) }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                )
            }
            // The text as typed: a comma at its end is the start of the next word.
            var typed by rememberSaveable { mutableStateOf(state.words.joinToString(", ")) }
            AppTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    viewModel.setWords(it)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.rule_words)) },
                supportingText = { Text(stringResource(R.string.rule_words_hint)) },
                singleLine = true,
            )
            GroupChoices(state, viewModel)
        }
    }
}

/** Where Iris sorted the message: with it a rule can be about all Offers. */
@Composable
private fun GroupChoices(
    state: RuleEditorUiState,
    viewModel: RuleEditorViewModel,
) {
    Choices(stringResource(R.string.rule_group)) {
        ChoicePill(label = stringResource(R.string.rule_group_any), selected = state.groups.isEmpty(), onClick = viewModel::anyGroup)
        (RuleEditorViewModel.GROUPS + state.groups).distinct().forEach { group ->
            ChoicePill(
                label = RuleEngine.categoryOf(group).displayName(),
                selected = group in state.groups,
                onClick = { viewModel.toggleGroup(group) },
            )
        }
    }
}

/** The message with every word a button; the chosen ones are filled. */
@Composable
private fun TappableMessage(
    body: String,
    words: List<String>,
    onToggle: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val chosen = SpanStyle(background = colors.primary, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
    val text =
        buildAnnotatedString {
            var at = 0
            for (word in WORD.findAll(body)) {
                append(body.substring(at, word.range.first))
                val picked = words.any { it.equals(word.value, ignoreCase = true) }
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = word.value,
                        styles = TextLinkStyles(style = if (picked) chosen else SpanStyle()),
                    ) { onToggle(word.value) },
                )
                append(word.value)
                pop()
                at = word.range.last + 1
            }
            append(body.substring(at))
        }
    Surface(shape = MaterialTheme.shapes.medium, color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.25f),
            color = colors.onSurface,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThenCard(
    state: RuleEditorUiState,
    viewModel: RuleEditorViewModel,
) {
    val then = state.then
    EditorCard(stringResource(R.string.rule_then)) {
        if (state.dueShown || then.addToDue) {
            SwitchLine(
                title = stringResource(R.string.action_add_to_due),
                hint = stringResource(R.string.rule_due_hint),
                checked = then.addToDue,
                onChange = { viewModel.setThen(then.copy(addToDue = it)) },
            )
            Unfold(then.addToDue) {
                AppTextField(
                    value = then.dueTitle.orEmpty(),
                    onValueChange = { viewModel.setThen(then.copy(dueTitle = it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.rule_due_title)) },
                    singleLine = true,
                )
            }
        }
        if (state.groups.isEmpty()) {
            Choices(stringResource(R.string.rule_sort)) {
                // A rule made elsewhere can sort into a group this page does not offer.
                (RuleEditorViewModel.CATEGORIES + state.category).distinct().forEach { option ->
                    ChoicePill(
                        label =
                            if (option == RuleAction.KEEP) {
                                stringResource(R.string.rule_as_usual)
                            } else {
                                RuleEngine.categoryOf(option).displayName()
                            },
                        selected = state.category == option,
                        onClick = { viewModel.setCategory(option) },
                    )
                }
            }
        }
        Choices(stringResource(R.string.rule_notify), stringResource(R.string.rule_notify_hint)) {
            listOf(
                null to R.string.rule_as_usual,
                RuleThen.NOTIFY_ALWAYS to R.string.rule_notify_always,
                RuleThen.NOTIFY_NEVER to R.string.rule_notify_never,
            ).forEach { (value, name) ->
                ChoicePill(
                    label = stringResource(name),
                    selected = then.notify == value,
                    onClick = { viewModel.setThen(then.copy(notify = value)) },
                )
            }
        }
        if (state.moneyShown || then.spendCategory != null || then.notCounted) {
            SpendLine(then) { viewModel.setThen(it) }
        }
        SwitchLine(stringResource(R.string.action_star), checked = then.star, onChange = { viewModel.setThen(then.copy(star = it)) })
        SwitchLine(
            stringResource(R.string.action_mark_read),
            checked = then.markRead,
            onChange = { viewModel.setThen(then.copy(markRead = it)) },
        )
        if (state.archivingEnabled) {
            SwitchLine(
                stringResource(R.string.action_archive),
                checked = then.archive,
                onChange = { viewModel.setThen(then.copy(archive = it)) },
            )
        }
        Choices(stringResource(R.string.rule_delete), stringResource(R.string.rule_delete_hint)) {
            ChoicePill(
                label = stringResource(R.string.rule_delete_never),
                selected = then.deleteAfterDays == null,
                onClick = { viewModel.setThen(then.copy(deleteAfterDays = null, deleteFrom = null)) },
            )
            (RuleEditorViewModel.DELETE_DAYS + listOfNotNull(then.deleteAfterDays)).distinct().sorted().forEach { days ->
                ChoicePill(
                    label = pluralStringResource(R.plurals.rule_days, days, days),
                    selected = then.deleteAfterDays == days,
                    onClick = { viewModel.setThen(then.copy(deleteAfterDays = days)) },
                )
            }
        }
        Hint(stringResource(R.string.rule_new_only))
    }
}

/** What its payment counts as in Money: one list, since "not at all" rules out the rest. */
@Composable
private fun SpendLine(
    then: RuleThen,
    onChange: (RuleThen) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val chosen = MerchantCategory.entries.firstOrNull { it.name == then.spendCategory }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.rule_spend), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Column {
            Surface(onClick = { open = true }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier.heightIn(min = 40.dp).padding(start = 14.dp, end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text =
                            when {
                                then.notCounted -> stringResource(R.string.rule_not_counted)
                                chosen != null -> stringResource(chosen.label())
                                else -> stringResource(R.string.rule_as_usual)
                            },
                        style = PillLabel,
                    )
                    Icon(Icons.Outlined.ExpandMore, contentDescription = null)
                }
            }
            AppDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                val pick: (RuleThen) -> Unit = {
                    open = false
                    onChange(it)
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rule_as_usual)) },
                    onClick = { pick(then.copy(spendCategory = null, notCounted = false)) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rule_not_counted)) },
                    onClick = { pick(then.copy(spendCategory = null, notCounted = true)) },
                )
                RuleEditorViewModel.SPEND.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(stringResource(category.label())) },
                        onClick = { pick(then.copy(spendCategory = category.name, notCounted = false)) },
                    )
                }
            }
        }
    }
}

/** The messages here the rule is about, so what it will do is seen before it is saved. */
@Composable
private fun MatchesCard(
    preview: RulePreview,
    addsToDue: Boolean,
) {
    val title =
        if (preview.count == 0) {
            stringResource(R.string.rule_matches_none)
        } else {
            pluralStringResource(R.plurals.rule_matches, preview.count, preview.count)
        }
    val dayFormat = DateTimeFormatter.ofPattern("d MMMM", rememberDisplayLocale())
    EditorCard(title) {
        if (preview.count == 0) Hint(stringResource(R.string.rule_matches_none_hint))
        preview.newest.forEach { sample ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = sample.message.body,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (addsToDue) {
                    val day = sample.dueDate
                    Text(
                        text =
                            if (day == null) {
                                stringResource(R.string.rule_match_no_day)
                            } else {
                                stringResource(R.string.rule_match_due, dueLine(sample, day, dayFormat))
                            },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (day == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

private fun dueLine(
    sample: RulePreview.Sample,
    day: LocalDate,
    format: DateTimeFormatter,
): String =
    listOfNotNull(
        sample.dueTitle,
        day.format(format),
        sample.dueAmount?.let { MoneyFormat.format(it, CurrencyCatalog.INR_CODE) },
    ).joinToString(", ")

@Composable
private fun MoreCard(
    state: RuleEditorUiState,
    viewModel: RuleEditorViewModel,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val wrongPattern = state.problem == RuleProblem.BAD_PATTERN || state.problem == RuleProblem.CATCH_ALL
    LaunchedEffect(wrongPattern) { if (wrongPattern) open = true }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TurningArrow(open)
                Text(stringResource(R.string.rule_more), style = MaterialTheme.typography.titleMedium)
            }
            Unfold(open) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.readsValues) Hint(stringResource(R.string.rule_reads_values))
                    if (state.sample.isNotBlank() && state.sender.isNotBlank()) GroupChoices(state, viewModel)
                    AppTextField(
                        value = state.notWords,
                        onValueChange = viewModel::setNotWords,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.rule_not_words)) },
                        supportingText = { Text(stringResource(R.string.rule_words_hint)) },
                        singleLine = true,
                    )
                    AppTextField(
                        value = state.name,
                        onValueChange = viewModel::setName,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.rule_name)) },
                        singleLine = true,
                    )
                    state.senderPattern?.let { pattern ->
                        PatternField(pattern, viewModel::setSenderPattern, R.string.rule_sender_pattern, wrongPattern)
                    }
                    PatternField(state.bodyPattern, viewModel::setBodyPattern, R.string.rule_body_pattern, wrongPattern)
                }
            }
        }
    }
}

@Composable
private fun PatternField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    wrong: Boolean,
) {
    AppTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        isError = wrong,
    )
}

/** Answer to a Save tap that came too early: what is missing, at the top where it is seen. */
@Composable
private fun ProblemCard(problem: RuleProblem) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text =
                stringResource(
                    when (problem) {
                        RuleProblem.NO_CONDITION -> R.string.rule_need_when
                        RuleProblem.NO_ACTION -> R.string.rule_need_then
                        RuleProblem.BAD_PATTERN -> R.string.rule_bad_pattern
                        RuleProblem.CATCH_ALL -> R.string.rule_catch_all
                    },
                ),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun EditorCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(
    title: String,
    hint: String? = null,
    pills: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { pills() }
        if (hint != null) Hint(hint)
    }
}

@Composable
private fun SwitchLine(
    title: String,
    hint: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (hint != null) Hint(hint)
        }
        AppSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A word of a message: letters and digits, with the marks found inside names, dates and addresses. */
private val WORD = Regex("[\\p{L}\\p{M}\\p{N}](?:[\\p{L}\\p{M}\\p{N}@&'._/-]*[\\p{L}\\p{M}\\p{N}])?")
