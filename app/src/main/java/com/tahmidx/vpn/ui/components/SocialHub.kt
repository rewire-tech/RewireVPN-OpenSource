package com.tahmidx.vpn.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tahmidx.vpn.R
import com.tahmidx.vpn.data.social.SocialLinks
import com.tahmidx.vpn.data.social.SocialPlatform
import com.tahmidx.vpn.ui.branding.BrandLogo
import com.tahmidx.vpn.ui.theme.TahmidxSpacing

/**
 * Four equal social destinations as quiet neutral tiles with monochrome icons.
 * No multi-color brand tints; platform identity comes from the accessible label.
 */
@Composable
fun SocialLinksRow(
    onOpen: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier,
    links: List<SocialPlatform> = SocialLinks.all,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TahmidxSpacing.xs),
        verticalAlignment = Alignment.Top,
    ) {
        links.forEach { platform ->
            SocialTarget(platform = platform, onOpen = onOpen, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SocialTarget(
    platform: SocialPlatform,
    onOpen: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = platform.enabled
    val label = platform.label
    val description = if (enabled) label else "$label, link unavailable"

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button) { onOpen(platform) }
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (enabled) 1f else 0.45f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(platform.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Optional neutral community card; not used on Home to keep it uncluttered. */
@Composable
fun SocialHubCard(
    onOpen: (SocialPlatform) -> Unit,
    modifier: Modifier = Modifier,
) {
    RewireCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(size = 36.dp)
            Spacer(Modifier.width(TahmidxSpacing.sm))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(R.string.social_brand_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.social_brand_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.height(TahmidxSpacing.md))
        SocialLinksRow(onOpen = onOpen)
    }
}
