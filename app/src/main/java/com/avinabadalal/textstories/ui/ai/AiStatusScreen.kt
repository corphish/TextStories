package com.avinabadalal.textstories.ui.ai

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avinabadalal.textstories.R
import com.avinabadalal.textstories.domain.ai.AiStatus
import com.avinabadalal.textstories.domain.ai.OnDeviceStatus

/** Explains how the app uses AI: the models, where each kind of request runs, and the on-device model state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiStatusScreen(onBack: () -> Unit, viewModel: AiStatusViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_status_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            status?.let { current ->
                if (!current.isEnabled) Text(stringResource(R.string.ai_switched_off), color = MaterialTheme.colorScheme.error)
                OnDeviceCard(current, onDownload = viewModel::download)
                InfoCard(stringResource(R.string.ai_cloud_models)) {
                    Text(stringResource(R.string.ai_cloud_writer, current.cloudModel))
                    Text(
                        if (current.useServerTemplate) stringResource(R.string.ai_cloud_template, current.templateId)
                        else stringResource(R.string.ai_cloud_in_app_prompt),
                    )
                    Text(stringResource(R.string.ai_cloud_lite, current.cloudLiteModel))
                }
                InfoCard(stringResource(R.string.ai_routing)) {
                    Text(stringResource(R.string.ai_routing_moderation))
                    Text(stringResource(R.string.ai_routing_short_edit, current.shortEditMaxLength))
                    Text(stringResource(R.string.ai_routing_new_story))
                    Text(stringResource(R.string.ai_routing_fallback))
                }
            }
        }
    }
}

@Composable
private fun OnDeviceCard(status: AiStatus, onDownload: () -> Unit) {
    InfoCard(stringResource(R.string.ai_on_device_models)) {
        Text(stringResource(R.string.ai_on_device_checks, status.onDeviceModel, stringResource(status.onDevice.label)))
        Text(stringResource(R.string.ai_on_device_edits, status.onDeviceEditModel, stringResource(status.onDeviceEdit.label)))
        val needsDownload = status.onDevice == OnDeviceStatus.DOWNLOADABLE || status.onDeviceEdit == OnDeviceStatus.DOWNLOADABLE
        if (needsDownload) {
            Button(onClick = onDownload) { Text(stringResource(R.string.ai_download)) }
        }
    }
}

@get:StringRes
private val OnDeviceStatus.label: Int
    get() = when (this) {
        OnDeviceStatus.AVAILABLE -> R.string.ai_state_available
        OnDeviceStatus.DOWNLOADING -> R.string.ai_state_downloading
        OnDeviceStatus.DOWNLOADABLE -> R.string.ai_state_downloadable
        OnDeviceStatus.UNAVAILABLE -> R.string.ai_state_unavailable
    }

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    OutlinedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
