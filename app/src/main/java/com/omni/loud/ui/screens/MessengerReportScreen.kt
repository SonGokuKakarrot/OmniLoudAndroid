package com.omni.loud.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.omni.loud.ui.theme.OmniColors

@Composable
fun MessengerReportScreen() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Messenger Integration",
                    style = MaterialTheme.typography.headlineMedium,
                    color = OmniColors.TextPrimary
                )
                Text(
                    text = "Technical report: confirmed facts, Android sandbox limits & RTC hook points",
                    style = MaterialTheme.typography.bodySmall,
                    color = OmniColors.TextSecondary
                )
            }
        }

        // Sandbox Reality Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = OmniColors.RoseDim.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, OmniColors.Rose.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = OmniColors.Rose,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Android Security Sandbox Boundary",
                            style = MaterialTheme.typography.titleMedium,
                            color = OmniColors.Rose
                        )
                        Text(
                            text = "A standard third-party Android app CANNOT intercept, process, or replace Facebook Messenger's private outgoing microphone stream. Running a SYSTEM_ALERT_WINDOW overlay or a separate AudioRecord instance does not alter Messenger's call audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OmniColors.TextPrimary.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Signal Pipeline Diagram Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OmniColors.RackSurface)
                    .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "REQUIRED RTC PIPELINE (MODIFIED BUILD)",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextSecondary
                )
                PipelineStep("1. Hardware Mic", "AudioRecord / Oboe / AAudio PCM16 @ 16–48 kHz", OmniColors.TextSecondary)
                PipelineArrow()
                PipelineStep("2. WebRTC / Rsys ADM", "Echo Cancellation (AEC3) runs BEFORE Omni DSP", OmniColors.Violet)
                PipelineArrow()
                PipelineStep("3. OmniDspEngine.process()", "Insert 10 ms FloatArray hook here (JNI or C++ port)", OmniColors.Cyan, highlight = true)
                PipelineArrow()
                PipelineStep("4. Opus Encoder & RTP", "Processed voice transmitted to Messenger call", OmniColors.Emerald)
            }
        }

        // What Works Now (Confirmed)
        item {
            ReportCard(
                title = "Confirmed Working in This App",
                icon = Icons.Rounded.CheckCircle,
                accent = OmniColors.Emerald,
                items = listOf(
                    "Draggable Compose floating panel (expanded rack + collapsed pill) using SYSTEM_ALERT_WINDOW and specialUse foreground service.",
                    "Live bidirectional sync between main app and floating overlay with SharedPreferences persistence across restarts.",
                    "Complete Kotlin float-PCM DSP engine: 6-band RBJ peaking EQ, 110 Hz low-shelf bass, 70 Hz HPF + 2.4 kHz voice presence, hysteresis noise gate, 5.4 kHz de-esser, noise-floor-aware AGC, soft-knee tanh saturator, and peak limiter.",
                    "Local DSP verification bench (synthetic speech + real AudioRecord mic metering) with live waveform, RMS/peak, GR, AGC, and gate telemetry.",
                    "Unit-tested DSP math verifying bypass, gain bounds, EQ response, bass shelf, voice enhancement, gate attenuation, de-esser, AGC, and hard clipping ceiling."
                )
            )
        }

        // What Is NOT Included / Assumptions
        item {
            ReportCard(
                title = "Unverified / Not Supplied in Repo",
                icon = Icons.Rounded.HelpOutline,
                accent = OmniColors.Amber,
                items = listOf(
                    "No Messenger APK, DEX patches, Rsys binaries, or browser extension files were included in the imported OmniLoudAndroid repository.",
                    "Therefore, exact obfuscated class/method names for your target Messenger APK version are unverified and must NOT be guessed or blindly patched.",
                    "Historical README note mentions earlier DEX patches only disabled selected settings calls — they did NOT invoke OmniDspEngine."
                )
            )
        }

        // Required Integration Points
        item {
            ReportCard(
                title = "Integration Points (Modified Messenger Build)",
                icon = Icons.Rounded.Code,
                accent = OmniColors.Cyan,
                items = listOf(
                    "Java Audio Layer (assumption — verify per APK): WebRTC-derived AudioRecord wrapper (commonly org.webrtc.audio.WebRtcAudioRecord) where 10 ms PCM16 frames are read before native handoff.",
                    "Native C++/JNI Layer (assumption — verify per APK): Meta Rsys / WebRTC AudioDeviceBuffer::DeliverRecordedData() or custom webrtc::AudioProcessing (APM) CustomProcessing module.",
                    "IPC Bridge: Messenger build must read OmniSettings safely via ContentProvider/Broadcast/AIDL (or embed controls directly inside Messenger) without per-frame IPC allocations.",
                    "Processing Order: Run Omni DSP AFTER Acoustic Echo Cancellation (AEC3) and BEFORE Opus encoding so nonlinear saturation and gain do not break echo cancellation.",
                    "Frame Format: Convert PCM16 shorts to normalized FloatArray [-1.0, 1.0], call OmniDspEngine.process(frame), then convert back with rounding + clamp."
                )
            )
        }

        // Cannot Be Tested Here
        item {
            ReportCard(
                title = "Cannot Be Tested Without Messenger Hook",
                icon = Icons.Rounded.Block,
                accent = OmniColors.Rose,
                items = listOf(
                    "Actual remote listener loudness, intelligibility, or distortion during a live Messenger 1:1 or group call.",
                    "Interaction with Meta's server-side/client-side AEC3, noise suppression (NS), and Opus codec bitrate adaptation.",
                    "End-to-end capture latency inside Messenger's native RTC thread and anti-tamper / signature verification checks."
                )
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PipelineStep(title: String, detail: String, accent: Color, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlight) OmniColors.CyanDim.copy(alpha = 0.55f) else OmniColors.ConsoleBay)
            .border(
                width = if (highlight) 1.2.dp else 1.dp,
                color = if (highlight) OmniColors.Cyan else OmniColors.Hairline,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (highlight) OmniColors.Cyan else OmniColors.TextPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = OmniColors.TextSecondary
            )
        }
    }
}

@Composable
private fun PipelineArrow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "↓",
            style = MaterialTheme.typography.labelMedium,
            color = OmniColors.TextMuted
        )
    }
}

@Composable
private fun ReportCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    items: List<String>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OmniColors.RackSurface)
            .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = OmniColors.TextPrimary
            )
        }
        items.forEach { bullet ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text("•", color = accent, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = bullet,
                    style = MaterialTheme.typography.bodySmall,
                    color = OmniColors.TextSecondary
                )
            }
        }
    }
}
