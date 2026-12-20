package com.kailashkhatiwada.kazo.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zionhuang.innertube.pages.HomePage

/** Kazo extra: mood picker cards on Home. Tapping a mood loads songs for it
 *  through the existing home category-chip engine. */
private data class Mood(val label: String, val query: String, val colors: List<Color>)

private val moods = listOf(
    Mood("Happy", "Happy hits songs", listOf(Color(0xFFF59E0B), Color(0xFFEF4444))),
    Mood("Romantic", "Romance", listOf(Color(0xFFEC4899), Color(0xFF8B5CF6))),
    Mood("Sad", "Sad songs", listOf(Color(0xFF3B82F6), Color(0xFF1E3A8A))),
    Mood("Chill", "Relax", listOf(Color(0xFF14B8A6), Color(0xFF0F766E))),
    Mood("Workout", "Workout", listOf(Color(0xFF22C55E), Color(0xFF166534))),
    Mood("Party", "Party", listOf(Color(0xFFA855F7), Color(0xFFEC4899))),
    Mood("Focus", "Focus", listOf(Color(0xFF64748B), Color(0xFF334155))),
    Mood("Sleep", "Sleep", listOf(Color(0xFF6366F1), Color(0xFF312E81))),
    Mood("Devotional", "Devotional bhajan songs", listOf(Color(0xFFF97316), Color(0xFFB45309))),
    Mood("Nepali", "Nepali songs", listOf(Color(0xFFDC2626), Color(0xFF2563EB))),
    Mood("Hindi Hits", "Hindi hits songs", listOf(Color(0xFFDB2777), Color(0xFFF59E0B))),
    Mood("Old Classics", "Old classic songs", listOf(Color(0xFF92400E), Color(0xFF451A03)))
)

@Composable
internal fun MoodSection(onSelectMood: (HomePage.Chip) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "How are you feeling today?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(moods) { mood ->
                Box(
                    modifier = Modifier
                        .width(118.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(mood.colors))
                        .clickable {
                            onSelectMood(
                                HomePage.Chip(
                                    title = mood.query,
                                    endpoint = null,
                                    deselectEndPoint = null
                                )
                            )
                        }
                        .padding(12.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = mood.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
