package com.avinabadalal.textstories.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.ai.AiRunInfo
import com.avinabadalal.textstories.domain.ai.AiRuntime
import com.avinabadalal.textstories.domain.ai.AiStep
import com.avinabadalal.textstories.domain.ai.AiStepKind
import com.avinabadalal.textstories.domain.ai.AiStepStatus

/**
 * Shows how an AI request is handled in one line: the action that is running now (or the result when it is
 * finished), with the runtime and model. Tapping it expands every stage with its status, the model that did it
 * and the changes that were applied.
 *
 * @param onDismiss hides the panel (offered in the expanded view); null to offer no hide button.
 */
@Composable
fun AiActivityPanel(steps: List<AiStep>, modifier: Modifier = Modifier, onDismiss: (() -> Unit)? = null) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val current = steps.lastOrNull { it.status == AiStepStatus.RUNNING } ?: steps.lastOrNull() ?: return
    OutlinedCard(modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusIcon(current.status)
                Text(
                    currentLine(steps, current),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(if (expanded) "▲" else "▼", style = MaterialTheme.typography.labelSmall)
            }
            if (expanded) {
                steps.forEach { StepRow(it) }
                if (onDismiss != null) TextButton(onClick = onDismiss) { Text(stringResource(R.string.hide)) }
            }
        }
    }
}

/** The single line shown while collapsed: the running action, or the outcome once nothing is running. */
@Composable
private fun currentLine(steps: List<AiStep>, current: AiStep): String {
    val finished = steps.none { it.status == AiStepStatus.RUNNING }
    if (finished && current.kind == AiStepKind.CHECK_RESULT && current.status == AiStepStatus.DONE) {
        val changes = steps.firstOrNull { it.kind == AiStepKind.APPLY_TOOLS }?.detail?.lines()?.size ?: 0
        return pluralStringResource(R.plurals.ai_done_changes, changes, changes)
    }
    val title = stringResource(current.kind.title)
    val run = current.run?.let { " · " + runLabel(it) }.orEmpty()
    val detail = if (current.status == AiStepStatus.FAILED || current.status == AiStepStatus.SKIPPED) {
        current.detail?.let { " · $it" }.orEmpty()
    } else {
        ""
    }
    return title + run + detail
}

@Composable
private fun StatusIcon(status: AiStepStatus) {
    when (status) {
        AiStepStatus.RUNNING -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        AiStepStatus.DONE -> Text("✓", color = MaterialTheme.colorScheme.primary)
        AiStepStatus.FAILED -> Text("✗", color = MaterialTheme.colorScheme.error)
        AiStepStatus.SKIPPED -> Text("–", color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun StepRow(step: AiStep) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusIcon(step.status)
            Text(stringResource(step.kind.title), style = MaterialTheme.typography.bodyMedium)
        }
        step.run?.let { RunChip(it) }
        step.detail?.takeIf { shouldShowDetail(step) }?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (step.status == AiStepStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp),
            )
        }
    }
}

/** Safe verdicts need no explanation; every other detail is useful. */
private fun shouldShowDetail(step: AiStep): Boolean =
    step.status != AiStepStatus.RUNNING && !(step.status == AiStepStatus.DONE && step.kind != AiStepKind.APPLY_TOOLS)

@Composable
private fun RunChip(run: AiRunInfo, modifier: Modifier = Modifier) {
    AssistChip(
        onClick = {},
        label = { Text(runLabel(run), style = MaterialTheme.typography.labelSmall) },
        modifier = modifier.padding(start = 16.dp),
    )
}

/** For example "On-device · Gemini Nano" or "Cloud · gemini-3.8-flash · server prompt template". */
@Composable
fun runLabel(run: AiRunInfo): String {
    val where = stringResource(if (run.runtime == AiRuntime.ON_DEVICE) R.string.ai_on_device else R.string.ai_cloud)
    val template = if (run.viaServerTemplate) " · " + stringResource(R.string.ai_server_template) else ""
    return "$where · ${run.model}$template"
}

@get:StringRes
private val AiStepKind.title: Int
    get() = when (this) {
        AiStepKind.CHECK_REQUEST -> R.string.ai_step_check_request
        AiStepKind.GENERATE -> R.string.ai_step_generate
        AiStepKind.APPLY_TOOLS -> R.string.ai_step_apply_tools
        AiStepKind.CHECK_RESULT -> R.string.ai_step_check_result
    }
