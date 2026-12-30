package ai.antigem.ui.voice

import ai.antigem.ui.components.uiSurfacePanel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.skydive.agent.core.AgentPrefs

/**
 * Chat empty-state layout matching Screenshot 1 while preserving AntiGem's active
 * Liquid Glass theme, colors, and typography tokens.
 */
@Composable
internal fun AuraChatEmptyState(
    onPromptSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val name = remember { AgentPrefs.getUserName(context).trim().ifBlank { "Akash" } }
    val suggestions = remember {
        listOf(
            "Create a mobile web app",
            "Analyze code and fix bugs",
            "Design a landing page"
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Hi $name, what's on\nyour mind?",
            fontSize = 28.sp,
            lineHeight = 35.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(24.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            suggestions.forEach { prompt ->
                Box(
                    modifier = Modifier
                        .uiSurfacePanel(CircleShape)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onPromptSelected(prompt) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = prompt,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
