package com.example.store_app.views.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.store_app.R
import com.example.store_app.ui.theme.BrandBlue
import com.example.store_app.ui.theme.BrandSky
import com.example.store_app.ui.theme.BrandViolet
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue

/**
 * En-tête de l'accueil : fond en dégradé, barre de recherche, notifications et messages.
 * Le fond est dessiné en code (drawWithCache) : aucune image à télécharger ni à décoder.
 */
@Composable
fun HomeHeader(
    onSearchClick: () -> Unit,
    onCameraClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                // Pinceaux créés une seule fois tant que la taille ne change pas.
                val background = Brush.linearGradient(
                    colors = listOf(BrandBlue, BrandViolet),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                val bigCircle = size.width * 0.45f
                onDrawBehind {
                    drawRect(background)
                    drawCircle(Color.White.copy(alpha = 0.08f), bigCircle, Offset(size.width * 0.92f, 0f))
                    drawCircle(BrandSky.copy(alpha = 0.25f), bigCircle * 0.5f, Offset(size.width * 0.05f, size.height))
                }
            }
            .statusBarsPadding() // le dégradé passe sous la barre d'état, le contenu non
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SearchBarButton(onSearchClick, onCameraClick, Modifier.weight(1f))
            val unread by com.example.store_app.models.remote.LiveNotifications.unread.collectAsStateWithLifecycle()
            HeaderIcon(Icons.Outlined.Notifications, stringResource(R.string.home_notifications), onNotificationsClick, badge = unread)
            HeaderIcon(AppIcons.Chat, stringResource(R.string.home_messages), onMessagesClick)
        }
    }
}

/**
 * Faux champ de recherche : un simple bouton qui ouvrira l'écran de recherche.
 * Plus léger qu'un vrai TextField, et le clavier ne s'ouvre pas sur l'accueil.
 */
@Composable
private fun SearchBarButton(onClick: () -> Unit, onCameraClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        modifier = modifier.height(50.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp)) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.home_search_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCameraClick) {
                Icon(
                    AppIcons.PhotoCamera,
                    contentDescription = stringResource(R.string.home_camera),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeaderIcon(icon: ImageVector, description: String, onClick: () -> Unit, badge: Int = 0) {
    IconButton(onClick = onClick) {
        BadgedBox(badge = { if (badge > 0) Badge { Text(if (badge > 99) "99+" else "$badge") } }) {
            Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}
