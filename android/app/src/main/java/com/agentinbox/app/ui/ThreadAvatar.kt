package com.agentinbox.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AvatarSpec(
    val label: String,
    val backgroundColor: Color,
    val contentColor: Color = Color.White
)

object AvatarResolver {
    fun resolve(
        agent: String,
        model: String? = null,
        customAvatar: String? = null
    ): AvatarSpec {
        if (!customAvatar.isNullOrBlank()) {
            return AvatarSpec(
                label = customAvatar.trim().take(2),
                backgroundColor = Color(0xFF546E7A)
            )
        }
        val m = (model ?: "").lowercase()
        if (m.contains("claude")) {
            return AvatarSpec(label = "C", backgroundColor = Color(0xFFD84315))
        }
        if (m.contains("qwen")) {
            return AvatarSpec(label = "Q", backgroundColor = Color(0xFF6A1B9A))
        }
        return when (agent.lowercase()) {
            "agy" -> AvatarSpec(label = "A", backgroundColor = Color(0xFF1E88E5))
            "hermes" -> AvatarSpec(label = "H", backgroundColor = Color(0xFF8E24AA))
            "opencode" -> AvatarSpec(label = "O", backgroundColor = Color(0xFF00897B))
            "codex" -> AvatarSpec(label = "X", backgroundColor = Color(0xFF2E7D32))
            "claude_code" -> AvatarSpec(label = "C", backgroundColor = Color(0xFFD84315))
            else -> AvatarSpec(
                label = agent.firstOrNull()?.uppercase() ?: "?",
                backgroundColor = Color(0xFF546E7A)
            )
        }
    }
}

@Composable
fun ThreadAvatar(
    agent: String,
    status: String,
    modifier: Modifier = Modifier,
    model: String? = null,
    customAvatar: String? = null,
    size: Dp = 40.dp
) {
    val spec = AvatarResolver.resolve(agent = agent, model = model, customAvatar = customAvatar)
    val dotColor = when (status) {
        "running" -> Color(0xFF2E7D32)
        "waiting_input" -> Color(0xFFEF6C00)
        "error" -> Color(0xFFC62828)
        else -> null
    }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(spec.backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = spec.label,
                color = spec.contentColor,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}