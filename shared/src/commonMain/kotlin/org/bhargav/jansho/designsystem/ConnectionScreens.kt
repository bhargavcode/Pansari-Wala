package org.bhargav.jansho.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.bhargav.jansho.generated.resources.Res
import org.bhargav.jansho.generated.resources.maintenance_retry
import org.bhargav.jansho.generated.resources.maintenance_title
import org.bhargav.jansho.generated.resources.net_offline_body
import org.bhargav.jansho.generated.resources.net_offline_title
import org.bhargav.jansho.generated.resources.net_pos_offline
import org.bhargav.jansho.generated.resources.net_server_body
import org.bhargav.jansho.generated.resources.net_server_title
import org.bhargav.jansho.generated.resources.net_slow_body
import org.bhargav.jansho.generated.resources.net_slow_hint
import org.bhargav.jansho.generated.resources.net_slow_title
import org.bhargav.jansho.net.ConnectionKind
import org.jetbrains.compose.resources.stringResource

@Composable
fun CalmStatusScreen(
    icon: ImageVector,
    title: String,
    body: String,
    onRetry: () -> Unit,
    showProgress: Boolean = false,
) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        modifier = Modifier.size(52.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                if (showProgress) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(0.46f),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) {
                    Text(stringResource(Res.string.maintenance_retry))
                }
            }
        }
    }
}

@Composable
fun ConnectionProblemScreen(kind: ConnectionKind, onRetry: () -> Unit) {
    val icon = when (kind) {
        ConnectionKind.Offline -> Icons.Outlined.WifiOff
        ConnectionKind.Slow -> Icons.Outlined.HourglassEmpty
        ConnectionKind.Server -> Icons.Outlined.CloudOff
    }
    val title = stringResource(
        when (kind) {
            ConnectionKind.Offline -> Res.string.net_offline_title
            ConnectionKind.Slow -> Res.string.net_slow_title
            ConnectionKind.Server -> Res.string.net_server_title
        },
    )
    val body = stringResource(
        when (kind) {
            ConnectionKind.Offline -> Res.string.net_offline_body
            ConnectionKind.Slow -> Res.string.net_slow_body
            ConnectionKind.Server -> Res.string.net_server_body
        },
    )
    CalmStatusScreen(
        icon = icon,
        title = title,
        body = body,
        onRetry = onRetry,
        showProgress = kind == ConnectionKind.Slow,
    )
}

@Composable
fun MaintenanceNotice(message: String, onRetry: () -> Unit) {
    CalmStatusScreen(
        icon = Icons.Outlined.CloudQueue,
        title = stringResource(Res.string.maintenance_title),
        body = message,
        onRetry = onRetry,
    )
}

/** Small card so PoS billing stays usable while online calls wait. */
@Composable
fun PosConnectionCard(kind: ConnectionKind, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val text = when (kind) {
        ConnectionKind.Offline -> stringResource(Res.string.net_pos_offline)
        ConnectionKind.Slow -> stringResource(Res.string.net_slow_hint)
        ConnectionKind.Server -> stringResource(Res.string.net_server_body)
    }
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                text,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            TextButton(onClick = onRetry) { Text(stringResource(Res.string.maintenance_retry)) }
        }
    }
}

@Composable
fun SlowConnectionHint(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.HourglassEmpty, contentDescription = null)
            Text(
                stringResource(Res.string.net_slow_hint),
                modifier = Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
