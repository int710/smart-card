package com.example.kiosksmc.app.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kiosksmc.R
import com.example.kiosksmc.app.contract.Destination

@Composable
internal fun FloatingTabBar(destination: Destination, navigate: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier =
                Modifier.widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .shadow(
                        18.dp,
                        CircleShape,
                        ambientColor = colors.primary.copy(alpha = .13f),
                        spotColor = colors.primary.copy(alpha = .16f),
                    ),
            shape = CircleShape,
            color = colors.surface.copy(alpha = .95f),
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Row(
                Modifier.background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surface.copy(alpha = .8f),
                                colors.primary.copy(alpha = .035f),
                            )
                        )
                    )
                    .selectableGroup()
                    .padding(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Destination.entries.forEach { tab ->
                    val selected = tab == destination
                    val color by
                        animateColorAsState(
                            if (selected) colors.primary else colors.onSurfaceVariant,
                            tween(180),
                            label = "tabTint",
                        )
                    val fill by
                        animateColorAsState(
                            if (selected) colors.primaryContainer else Color.Transparent,
                            tween(180),
                            label = "tabFill",
                        )
                    val scale by
                        animateFloatAsState(
                            if (selected) 1.04f else 1f,
                            tween(180),
                            label = "tabScale",
                        )
                    Surface(
                        color = fill,
                        shape = CircleShape,
                        modifier =
                            Modifier.weight(1f)
                                .selectable(selected, role = Role.Tab, onClick = { navigate(tab) }),
                    ) {
                        Column(
                            Modifier.heightIn(min = 58.dp)
                                .padding(horizontal = 2.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                painterResource(
                                    when (tab) {
                                        Destination.HOME -> R.drawable.ic_home
                                        Destination.CARDS -> R.drawable.ic_cards
                                        Destination.HISTORY -> R.drawable.ic_history
                                        Destination.PROFILE -> R.drawable.ic_user
                                    }
                                ),
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(23.dp).scale(scale),
                            )
                            Text(
                                tab.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight =
                                    if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
