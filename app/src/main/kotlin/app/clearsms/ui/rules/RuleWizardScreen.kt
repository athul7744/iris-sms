package app.clearsms.ui.rules

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.clearsms.R
import app.clearsms.data.rules.RuleEngine
import app.clearsms.domain.model.CategorizationResult
import app.clearsms.domain.rules.RuleSuggester
import app.clearsms.domain.rules.SenderRule
import app.clearsms.domain.rules.SuggestedToken
import app.clearsms.domain.rules.TokenKind
import app.clearsms.ui.components.AppAlertDialog
import app.clearsms.ui.components.AppDropdownMenu
import app.clearsms.ui.components.AppSwitch
import app.clearsms.ui.components.AppTextField
import app.clearsms.ui.components.DialogButton
import app.clearsms.ui.components.IconTile
import app.clearsms.ui.components.Motion
import app.clearsms.ui.components.TurningArrow
import app.clearsms.ui.components.Unfold
import app.clearsms.ui.components.displayName
import app.clearsms.ui.components.extractKeyLabel
import app.clearsms.ui.components.pressScale
import app.clearsms.ui.navigation.DetailTitle
import app.clearsms.ui.navigation.DetailTopBar
import app.clearsms.ui.theme.PillLabel

/*
 * The rule-JSON ids a wizard chip SELECTS (what `action.category` /
 * `action.sub_category` store, read back by `RuleEngine.categoryOf` /
 * `subCategoryOf`). Never shown: each chip's label is the id's category
 * resolved to its string resource, see `CategoryLabels.kt`.
 */
private val CATEGORY_OPTIONS = listOf("important", "promotional", "personal", "otp", "unknown", "spam")
private val SUB_CATEGORY_OPTIONS =
    listOf(
        "transaction",
        "otp",
        "bill",
        "bank_alert",
        "government",
        "recharge",
        "investment",
        "delivery",
        "offer",
        "scam",
        "general",
    )

/**
 * Guided rule-creation wizard: the source message is analyzed into tappable
 * tokens and the app composes the regex - no hand-written patterns required.
 * An "Advanced: edit pattern" escape hatch remains for power users.
 */
@Composable
fun RuleWizardScreen(
    onBack: () -> Unit,
    onOpenSortSetting: () -> Unit = onBack,
    viewModel: RuleWizardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // A sender-bound rule has already been applied by the time this fires, so
    // the screen just closes and the inbox visibly reflects it. A rule that
    // could match anything is held here to say so - closing silently is what
    // made saving a rule look like it did nothing.
    val needsFullResort = state.applyOutcome is RuleApplyOutcome.NeedsFullResort
    LaunchedEffect(state.saved, needsFullResort) {
        if (state.saved && !needsFullResort) onBack()
    }

    // The one-step alternative, offered on top of the wizard whenever the
    // sender is known: most people who open "Change category" only want
    // "everything from this sender is promotional", not a pattern.
    var quickSenderRule by remember { mutableStateOf(false) }
    if (quickSenderRule) {
        SenderRuleDialog(
            sender = state.sourceSender,
            onDismiss = { quickSenderRule = false },
            onSaved = { onBack() },
        )
    }

    if (state.saved && needsFullResort) {
        AppAlertDialog(
            onDismissRequest = onBack,
            title = { Text(stringResource(R.string.rule_saved_needs_resort_title)) },
            text = { Text(stringResource(R.string.rule_saved_needs_resort_body)) },
            confirmButton = {
                DialogButton(onClick = onOpenSortSetting) {
                    Text(stringResource(R.string.rule_saved_show_me))
                }
            },
            dismissButton = {
                TextButton(onClick = onBack) { Text(stringResource(R.string.action_not_now)) }
            },
        )
    }

    Scaffold(
        topBar = {
            DetailTopBar(
                title = {
                    DetailTitle(
                        stringResource(
                            if (state.editingRuleId != null) R.string.rule_wizard_title_edit else R.string.rule_wizard_title,
                        ),
                    )
                },
                onBack = onBack,
            )
        },
        floatingActionButton = {
            if (state.analyzed) {
                WideButton(label = stringResource(R.string.action_save), icon = Icons.Outlined.CheckCircle, onClick = viewModel::save)
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.saveBlocked) {
                state.validationError?.let { error ->
                    SaveBlockedBanner(text = validationErrorText(error, state.validationDetail))
                }
            }
            if (state.editingRuleId == null && state.sourceSender.isNotBlank()) {
                QuickSenderRuleCard(sender = state.sourceSender, onClick = { quickSenderRule = true })
            }
            if (!state.analyzed) {
                SampleMessageStep(state, viewModel)
            } else {
                // Editing an existing rule has no source message to show.
                if (state.sourceBody.isNotBlank()) SourceMessageStep(state, viewModel)
                CategoryStep(state, viewModel)
                ExtractionStep(state, viewModel)
                ConditionsStep(state, viewModel)
                TestStep(state, viewModel)
                SaveStep(state, viewModel)
                // Room to scroll the last step clear of the Save button.
                Spacer(Modifier.height(72.dp))
            }
        }
    }
}

/** Step 0 (only when the wizard is opened without a message): paste a sample. */
@Composable
private fun SampleMessageStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    StepCard(title = stringResource(R.string.rule_wizard_step_source)) {
        AppTextField(
            value = state.sourceSender,
            onValueChange = viewModel::onSourceSenderChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_sample_sender)) },
            singleLine = true,
        )
        AppTextField(
            value = state.sourceBody,
            onValueChange = viewModel::onSourceBodyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_sample_body)) },
            minLines = 3,
        )
        TextButton(onClick = viewModel::analyze, enabled = state.sourceBody.isNotBlank()) {
            Text(stringResource(R.string.rule_wizard_analyze))
        }
    }
}

/** Step 1: source message with detected tokens as tappable inline highlights. */
@Composable
private fun SourceMessageStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    StepCard(
        title = stringResource(R.string.rule_wizard_step_source),
        subtitle = stringResource(R.string.rule_wizard_step_source_hint),
    ) {
        if (state.sourceSender.isNotBlank()) {
            Text(
                text = state.sourceSender,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        HighlightedMessage(state, viewModel)
    }
}

@Composable
private fun HighlightedMessage(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    val capturedStyle =
        SpanStyle(
            background = MaterialTheme.colorScheme.primaryContainer,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold,
        )
    val keywordStyle =
        SpanStyle(
            background = MaterialTheme.colorScheme.tertiaryContainer,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    val idleStyle =
        SpanStyle(
            background = MaterialTheme.colorScheme.surfaceVariant,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    val body = state.sourceBody
    val annotated =
        buildAnnotatedString {
            var pos = 0
            state.tokens.withIndex().sortedBy { it.value.start }.forEach { (index, token) ->
                if (token.start < pos) return@forEach
                append(body.substring(pos, token.start))
                val style =
                    when {
                        token.kind == TokenKind.KEYWORD && token.literal in state.mustContain -> keywordStyle
                        token.kind == TokenKind.KEYWORD -> idleStyle
                        (state.tokenFields[index] ?: FIELD_IGNORE) != FIELD_IGNORE -> capturedStyle
                        else -> idleStyle
                    }
                val link =
                    LinkAnnotation.Clickable(
                        tag = "token:$index",
                        styles = TextLinkStyles(style = style),
                    ) { viewModel.toggleToken(index) }
                pushLink(link)
                append(body.substring(token.start, token.end))
                pop()
                pos = token.end
            }
            append(body.substring(pos))
        }
    Text(text = annotated, style = MaterialTheme.typography.bodyMedium)
}

/** Step 2: category + sub-category as chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    StepCard(title = stringResource(R.string.rule_wizard_step_category)) {
        Text(stringResource(R.string.rule_wizard_category), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORY_OPTIONS.forEach { option ->
                ChoicePill(
                    selected = state.category == option,
                    onClick = { viewModel.onCategoryChange(option) },
                    label = RuleEngine.categoryOf(option).displayName(),
                )
            }
        }
        Text(stringResource(R.string.rule_wizard_sub_category), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SUB_CATEGORY_OPTIONS.forEach { option ->
                ChoicePill(
                    selected = state.subCategory == option,
                    onClick = {
                        viewModel.onSubCategoryChange(if (state.subCategory == option) null else option)
                    },
                    label = RuleEngine.subCategoryOf(option)?.displayName() ?: option,
                )
            }
        }
    }
}

/** Step 3: detected values with a target-field selector per row. */
@Composable
private fun ExtractionStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    val rows = state.tokens.withIndex().filter { it.value.kind != TokenKind.KEYWORD }
    StepCard(title = stringResource(R.string.rule_wizard_step_extract)) {
        if (rows.isEmpty()) {
            if (state.extract.isNotEmpty()) {
                // Edit mode: extracts loaded from the rule, editable only
                // through the advanced pattern editor.
                state.extract.forEach { (key, value) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = extractKeyLabel(key), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.rule_wizard_extract_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        rows.forEach { (index, token) ->
            TokenRow(
                token = token,
                field = state.tokenFields[index] ?: FIELD_IGNORE,
                onFieldChange = { viewModel.setTokenField(index, it) },
            )
        }
        StepError(state, WizardField.EXTRACT)
    }
}

@Composable
private fun TokenRow(
    token: SuggestedToken,
    field: String,
    onFieldChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = token.literal,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = tokenKindLabel(token.kind),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FieldSelector(field = field, onFieldChange = onFieldChange)
    }
}

@Composable
private fun FieldSelector(
    field: String,
    onFieldChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        onClick = { expanded = true },
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(start = 14.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (field ==
                    FIELD_IGNORE
                ) {
                    stringResource(R.string.rule_wizard_field_ignore)
                } else {
                    extractKeyLabel(field)
                },
                style = PillLabel,
            )
            Icon(Icons.Outlined.ExpandMore, contentDescription = null)
        }
    }
    AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        (listOf(FIELD_IGNORE) + RuleSuggester.Fields.ALL).forEach { option ->
            DropdownMenuItem(
                text = {
                    Text(if (option == FIELD_IGNORE) stringResource(R.string.rule_wizard_field_ignore) else extractKeyLabel(option))
                },
                onClick = {
                    expanded = false
                    onFieldChange(option)
                },
            )
        }
    }
}

/** Step 4: must-contain keyword chips, must-not-contain, sender binding. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionsStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    StepCard(title = stringResource(R.string.rule_wizard_step_conditions)) {
        if (state.keywordOptions.isNotEmpty()) {
            Text(stringResource(R.string.rule_wizard_keywords_hint), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.keywordOptions.forEach { word ->
                    ChoicePill(
                        selected = word in state.mustContain,
                        onClick = { viewModel.toggleKeyword(word) },
                        label = word,
                    )
                }
            }
        }
        AppTextField(
            value = state.mustNotContain,
            onValueChange = viewModel::onMustNotContainChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_must_not)) },
            isError = state.validationError == WizardValidationError.MUST_NOT_CONTAIN_PRESENT,
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.rule_wizard_bind_sender),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (state.composedSenderPattern.isNotBlank()) {
                    Text(
                        text = state.composedSenderPattern,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AppSwitch(checked = state.bindSender, onCheckedChange = viewModel::onBindSenderChange)
        }
        StepError(state, WizardField.CONDITIONS)
    }
}

/** Step 5: generated pattern preview, source verdict, and a second test message. */
@Composable
private fun TestStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    var patternVisible by remember { mutableStateOf(false) }
    var advancedOpen by remember { mutableStateOf(false) }
    val patternError = state.validationError?.field == WizardField.PATTERN
    // A pattern problem is only fixable in the advanced editor, so a
    // rejected pattern opens it rather than pointing at a closed drawer.
    LaunchedEffect(patternError) {
        if (patternError) advancedOpen = true
    }
    StepCard(title = stringResource(R.string.rule_wizard_step_test)) {
        TextButton(onClick = { patternVisible = !patternVisible }) {
            TurningArrow(patternVisible)
            Text(
                stringResource(
                    if (patternVisible) R.string.rule_wizard_hide_pattern else R.string.rule_wizard_show_pattern,
                ),
            )
        }
        Unfold(patternVisible) {
            SelectionContainer {
                Text(
                    text = state.effectiveBodyPattern,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
        if (state.sourceBody.isNotBlank()) {
            Verdict(
                matched = state.sourceResult != null,
                matchedText = stringResource(R.string.rule_wizard_source_match),
                unmatchedText = stringResource(R.string.rule_wizard_source_no_match),
            )
            ExtractedValues(state.sourceResult)
        }

        Text(
            text = stringResource(R.string.rule_wizard_try_another),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 12.dp),
        )
        AppTextField(
            value = state.testSender,
            onValueChange = viewModel::onTestSenderChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_test_sender)) },
            singleLine = true,
        )
        AppTextField(
            value = state.testBody,
            onValueChange = viewModel::onTestBodyChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_test_body)) },
            minLines = 2,
        )
        if (state.testBody.isNotBlank()) {
            Verdict(
                matched = state.testResult != null,
                matchedText =
                    stringResource(
                        R.string.rule_wizard_test_match,
                        state.testResult
                            ?.category
                            ?.displayName()
                            .orEmpty(),
                        "",
                    ).trim(),
                unmatchedText = stringResource(R.string.rule_wizard_test_no_match),
            )
            ExtractedValues(state.testResult)
        }

        // Secondary, clearly out of the happy path: raw pattern editing.
        TextButton(onClick = { advancedOpen = !advancedOpen }) {
            Text(stringResource(R.string.rule_wizard_advanced))
        }
        Unfold(advancedOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField(
                    value = state.effectiveBodyPattern,
                    onValueChange = viewModel::onPatternOverrideChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.rule_wizard_body_pattern)) },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    isError = patternError,
                    minLines = 2,
                )
                if (state.patternOverride != null) {
                    TextButton(onClick = viewModel::resetPatternOverride) {
                        Text(stringResource(R.string.rule_wizard_advanced_reset))
                    }
                }
            }
        }
        StepError(state, WizardField.PATTERN)
    }
}

/** Step 6: name + priority (defaults into the user band) + validation errors. */
@Composable
private fun SaveStep(
    state: RuleWizardUiState,
    viewModel: RuleWizardViewModel,
) {
    StepCard(title = stringResource(R.string.rule_wizard_step_save)) {
        AppTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_name)) },
            singleLine = true,
        )
        AppTextField(
            value = state.priority,
            onValueChange = viewModel::onPriorityChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.rule_wizard_priority)) },
            supportingText = { Text(stringResource(R.string.rule_wizard_priority_hint)) },
            singleLine = true,
        )
        state.validationError?.let { error ->
            Text(
                text = stringResource(R.string.rule_error_cannot_save, validationErrorText(error, state.validationDetail)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The validation message, shown inside the step whose control caused it. */
@Composable
private fun StepError(
    state: RuleWizardUiState,
    field: WizardField,
) {
    val error = state.validationError ?: return
    if (error.field != field) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.HighlightOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = validationErrorText(error, state.validationDetail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/** Answer to a Save tap on an invalid rule: what is wrong, at the top where it is seen. */
@Composable
private fun SaveBlockedBanner(text: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.rule_error_not_saved_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/** Shortcut to the one-step sender rule, above the full wizard. */
@Composable
private fun QuickSenderRuleCard(
    sender: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(
                icon = Icons.AutoMirrored.Outlined.Label,
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.rule_wizard_quick_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.rule_wizard_quick_body, SenderRule.senderCore(sender)),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.rule_wizard_quick_action),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** One of several choices on a card, where a [app.clearsms.ui.components.FilterPill] would blend in. */
@Composable
internal fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (selected) colors.primary else colors.surfaceVariant, Motion.change(), label = "choice")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurface, Motion.change(), label = "choice name")
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.pressScale(source),
        shape = MaterialTheme.shapes.small,
        color = fill,
        contentColor = ink,
        interactionSource = source,
    ) {
        Text(
            text = label,
            style = PillLabel,
            maxLines = 1,
            modifier = Modifier.heightIn(min = 40.dp).wrapContentHeight().padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun StepCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            content()
        }
    }
}

@Composable
private fun Verdict(
    matched: Boolean,
    matchedText: String,
    unmatchedText: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (matched) Icons.Outlined.CheckCircle else Icons.Outlined.HighlightOff,
            contentDescription = null,
            tint = if (matched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
        )
        Text(
            text = if (matched) matchedText else unmatchedText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (matched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
        )
    }
}

/** Key/value table of what the rule extracted from a test message. */
@Composable
private fun ExtractedValues(result: CategorizationResult?) {
    val extracted = result?.extracted.orEmpty()
    if (extracted.isEmpty()) return
    Text(stringResource(R.string.rule_wizard_extracted_values), style = MaterialTheme.typography.labelLarge)
    extracted.forEach { (key, value) ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = extractKeyLabel(key), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Plain-language message for a validation failure: what is wrong and how to
 * fix it, quoting the offending word/field/reason ([detail]) when there is one.
 */
@Composable
private fun validationErrorText(
    error: WizardValidationError,
    detail: String?,
): String {
    val quoted = detail.orEmpty()
    return when (error) {
        WizardValidationError.NEEDS_SAMPLE -> {
            stringResource(R.string.rule_error_needs_sample)
        }

        WizardValidationError.NO_CONDITIONS -> {
            stringResource(R.string.rule_error_no_conditions)
        }

        WizardValidationError.INVALID_PATTERN -> {
            stringResource(R.string.rule_error_invalid_pattern, quoted)
        }

        WizardValidationError.INVALID_SENDER_PATTERN -> {
            stringResource(R.string.rule_error_invalid_sender_pattern, quoted)
        }

        WizardValidationError.CATCH_ALL_WRAPPER -> {
            stringResource(R.string.rule_error_catch_all)
        }

        WizardValidationError.DUPLICATE_FIELD -> {
            stringResource(R.string.rule_error_duplicate_field, quoted)
        }

        WizardValidationError.CAPTURE_MISMATCH -> {
            val (needed, have) = quoted.split('/').let { (it.getOrNull(0) ?: "?") to (it.getOrNull(1) ?: "?") }
            stringResource(R.string.rule_error_capture_mismatch, needed, have)
        }

        WizardValidationError.SENDER_NOT_MATCHING -> {
            stringResource(R.string.rule_error_sender_not_matching, quoted)
        }

        WizardValidationError.BODY_PATTERN_NOT_MATCHING -> {
            stringResource(R.string.rule_error_body_not_matching)
        }

        WizardValidationError.MUST_CONTAIN_MISSING -> {
            stringResource(R.string.rule_error_must_contain_missing, quoted)
        }

        WizardValidationError.MUST_NOT_CONTAIN_PRESENT -> {
            stringResource(R.string.rule_error_must_not_present, quoted)
        }

        WizardValidationError.NO_SOURCE_MATCH -> {
            stringResource(R.string.rule_error_no_source_match)
        }
    }
}

@Composable
private fun tokenKindLabel(kind: TokenKind): String =
    stringResource(
        when (kind) {
            TokenKind.AMOUNT -> R.string.rule_token_amount
            TokenKind.BALANCE -> R.string.rule_token_balance
            TokenKind.ACCOUNT_LAST4 -> R.string.rule_token_account
            TokenKind.OTP_CODE -> R.string.rule_token_otp
            TokenKind.DATE -> R.string.rule_token_date
            TokenKind.REFERENCE -> R.string.rule_token_reference
            TokenKind.PERCENT -> R.string.rule_token_percent
            TokenKind.GENERIC_NUMBER -> R.string.rule_token_number
            TokenKind.VENDOR -> R.string.rule_token_vendor
            TokenKind.KEYWORD -> R.string.rule_token_keyword
        },
    )
