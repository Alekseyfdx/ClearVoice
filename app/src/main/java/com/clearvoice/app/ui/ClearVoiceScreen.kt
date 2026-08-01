package com.clearvoice.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clearvoice.app.R
import com.clearvoice.app.ui.theme.OceanDeep
import com.clearvoice.app.ui.theme.OceanMid
import com.clearvoice.app.ui.theme.SignalTeal
import com.clearvoice.app.ui.theme.SignalTealDark

data class ClearVoiceUiState(
    val status: String,
    val effectsLabel: String,
    val isRecording: Boolean = false,
    val isBusy: Boolean = false,
    val canShare: Boolean = false,
    val noiseBefore: Double? = null,
    val noiseAfter: Double? = null,
)

@Composable
fun ClearVoiceScreen(
    state: ClearVoiceUiState,
    onRecordClick: () -> Unit,
    onImportClick: () -> Unit,
    onCleanSampleClick: () -> Unit,
    onShareClick: () -> Unit,
) {
    val scroll = rememberScrollState()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(OceanDeep, OceanMid, OceanDeep),
                ),
            ),
    ) {
        WaveBackdrop(modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("brandTitle"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(36.dp))

            RecordControl(
                isRecording = state.isRecording,
                enabled = !state.isBusy || state.isRecording,
                onClick = onRecordClick,
            )

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onImportClick,
                    enabled = !state.isBusy && !state.isRecording,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("importButton"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.action_import))
                }
                OutlinedButton(
                    onClick = onCleanSampleClick,
                    enabled = !state.isBusy && !state.isRecording,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cleanButton"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(stringResource(R.string.action_clean))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onShareClick,
                enabled = state.canShare && !state.isBusy && !state.isRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shareButton"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalTeal,
                    contentColor = OceanDeep,
                    disabledContainerColor = SignalTealDark.copy(alpha = 0.35f),
                    disabledContentColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                ),
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.action_share))
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = state.effectsLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("effectsText"),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = state.status,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("statusText"),
            )

            AnimatedVisibility(
                visible = state.noiseBefore != null && state.noiseAfter != null,
                enter = fadeIn() + slideInVertically { it / 2 },
            ) {
                val before = state.noiseBefore
                val after = state.noiseAfter
                if (before != null && after != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    NoiseMeter(before = before, after = after)
                }
            }
        }
    }
}

@Composable
private fun RecordControl(
    isRecording: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val pulse = rememberInfiniteTransition(label = "recordPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isRecording) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "recordScale",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(148.dp)
            .scale(scale)
            .testTag("recordButton"),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isRecording) MaterialTheme.colorScheme.error else SignalTeal,
            contentColor = if (isRecording) MaterialTheme.colorScheme.onError else OceanDeep,
        ),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (isRecording) R.string.action_stop else R.string.action_record,
                ),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun NoiseMeter(before: Double, after: Double) {
    val max = maxOf(before, after, 1.0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("noiseMeter"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.noise_meter_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(12.dp))
        MeterBar(label = stringResource(R.string.noise_before), value = before, max = max)
        Spacer(modifier = Modifier.height(8.dp))
        MeterBar(label = stringResource(R.string.noise_after), value = after, max = max, highlight = true)
    }
}

@Composable
private fun MeterBar(label: String, value: Double, max: Double, highlight: Boolean = false) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = MaterialTheme.colorScheme.secondary)
            Text("%.1f".format(value), color = MaterialTheme.colorScheme.onBackground)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val fraction = (value / max).toFloat().coerceIn(0f, 1f)
            drawRoundRect(
                color = SignalTealDark.copy(alpha = 0.35f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
            )
            drawRoundRect(
                color = if (highlight) SignalTeal else MistBarColor,
                size = androidx.compose.ui.geometry.Size(size.width * fraction, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
            )
        }
    }
}

private val MistBarColor = androidx.compose.ui.graphics.Color(0xFFB7CBC7)

@Composable
private fun WaveBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waves")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    Canvas(modifier = modifier) {
        val path = Path()
        val amplitude = size.height * 0.03f
        val midY = size.height * 0.72f
        path.moveTo(0f, midY)
        var x = 0f
        while (x <= size.width) {
            val y = midY + kotlin.math.sin((x / size.width) * 4f * Math.PI + phase).toFloat() * amplitude
            path.lineTo(x, y)
            x += 8f
        }
        drawPath(
            path = path,
            color = SignalTeal.copy(alpha = 0.22f),
            style = Stroke(width = 3f, cap = StrokeCap.Round),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(SignalTeal.copy(alpha = 0.18f), OceanDeep.copy(alpha = 0f)),
                center = Offset(size.width * 0.5f, size.height * 0.28f),
                radius = size.minDimension * 0.55f,
            ),
            radius = size.minDimension * 0.55f,
            center = Offset(size.width * 0.5f, size.height * 0.28f),
        )
    }
}
