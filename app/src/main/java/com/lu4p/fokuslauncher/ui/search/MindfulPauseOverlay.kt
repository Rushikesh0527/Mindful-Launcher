package com.lu4p.fokuslauncher.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lu4p.fokuslauncher.search.MindfulPauseRequest
import kotlinx.coroutines.delay

@Composable
fun MindfulPauseOverlay(
    request: MindfulPauseRequest,
    onDismiss: () -> Unit,
    onProceed: () -> Unit,
) {
    var remainingSeconds by remember(request) { mutableIntStateOf(request.durationSeconds) }

    LaunchedEffect(request) {
        remainingSeconds = request.durationSeconds
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        }
    }

    BackHandler(onBack = onDismiss)

    val infiniteTransition = rememberInfiniteTransition(label = "breath")
    val breathScale by
        infiniteTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.08f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "breath_scale",
        )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0A1315))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Take a breath",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Do you really want to open ${request.appLabel}?",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(48.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(180.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .scale(breathScale)
                            .background(
                                Color(0xFF4ADE80).copy(alpha = 0.18f),
                                CircleShape,
                            ),
                )
                Box(
                    modifier =
                        Modifier
                            .size(104.dp)
                            .scale(breathScale)
                            .background(
                                Color(0xFF4ADE80).copy(alpha = 0.35f),
                                CircleShape,
                            ),
                )
                Text(
                    text = if (remainingSeconds > 0) "${remainingSeconds}s" else "Ready",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onDismiss,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4ADE80),
                        contentColor = Color(0xFF0A1315),
                    ),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(
                    text = "Stay Mindful (Go Back)",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onProceed,
                enabled = remainingSeconds == 0,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(
                    text =
                        if (remainingSeconds > 0) {
                            "Wait ${remainingSeconds}s to open ${request.appLabel}"
                        } else {
                            "Continue to ${request.appLabel}"
                        },
                    color =
                        if (remainingSeconds == 0) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.4f)
                        },
                )
            }
        }
    }
}
