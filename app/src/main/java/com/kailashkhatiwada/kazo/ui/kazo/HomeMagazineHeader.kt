package com.kailashkhatiwada.kazo.ui.kazo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kailashkhatiwada.kazo.ui.extras.KazoWave

/**
 * Clean Home header (v2.3.2): greeting + profile shortcut, search bar and
 * a small mood row — nothing else. Create/Lab features live in the
 * Create, Discover and Profile tabs so Home stays calm and song-first.
 * Song rails render below this.
 */
@Composable
fun HomeMagazineHeader(
    userName: String?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onShuffle: () -> Unit,
    onOpenProfile: () -> Unit,
    onSearch: () -> Unit,
    onSelectMood: (KazoMood) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "KAZO",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    KazoWave(modifier = Modifier.width(44.dp).height(10.dp), barCount = 12)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (userName.isNullOrBlank()) {
                        kazoGreeting()
                    } else {
                        "${kazoGreeting()}, ${userName.trim().substringBefore(" ")}"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "What are we playing today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onShuffle) {
                Icon(
                    imageVector = Icons.Default.Casino,
                    contentDescription = "Shuffle play",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (isRefreshing) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh home feed",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            KazoAvatar(name = userName, onClick = onOpenProfile)
        }

        Spacer(Modifier.height(20.dp))

        KazoSearchBar(
            onClick = onSearch,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Mood",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(12.dp))
        KazoMoodOrbRow(onSelectMood = onSelectMood)
    }
}
