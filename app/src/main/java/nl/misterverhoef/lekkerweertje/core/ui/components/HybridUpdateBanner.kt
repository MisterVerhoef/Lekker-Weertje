package nl.misterverhoef.lekkerweertje.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen
import nl.misterverhoef.lekkerweertje.core.update.HybridUpdateSummary

/**
 * Subtle OLED Liquid Crystal update banner displayed on the Weather Home screen
 * when a Play In-App Update or GitHub release update is available, downloading, or ready to restart.
 */
@Composable
fun HybridUpdateBanner(
    summary: HybridUpdateSummary,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val accent = if (summary.isReadyToRestart) StatusGreen else glass.accent
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidCrystalSurface(
                glass = glass,
                shape = shape,
                borderColorOverride = accent.copy(alpha = 0.52f)
            )
            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag("home_update_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (summary.isReadyToRestart) Icons.Outlined.RestartAlt else Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (summary.subtitle.isNotBlank()) {
                    Text(
                        text = summary.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (summary.primaryActionLabel.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = summary.primaryActionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                        .border(0.8.dp, accent.copy(alpha = 0.45f), CircleShape)
                        .clickable(role = Role.Button, onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("home_update_action_button")
                )
            }

            if (summary.canDismissBanner) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("home_update_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Sluit updatemelding",
                        tint = glass.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }

        if (summary.isDownloading) {
            Spacer(Modifier.height(6.dp))
            val progress = summary.downloadProgress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = glass.borderSubtle,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .height(4.dp)
                        .testTag("home_update_progress")
                )
            } else {
                LinearProgressIndicator(
                    color = accent,
                    trackColor = glass.borderSubtle,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .height(4.dp)
                        .testTag("home_update_progress")
                )
            }
        }
    }
}
