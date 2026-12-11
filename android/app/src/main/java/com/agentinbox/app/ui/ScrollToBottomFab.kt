package com.agentinbox.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agentinbox.app.R

fun isNearBottom(
    lastVisibleIndex: Int?,
    totalItems: Int,
    threshold: Int = 2
): Boolean {
    if (totalItems <= 0) return true
    if (lastVisibleIndex == null) return true
    return lastVisibleIndex >= (totalItems - 1 - threshold).coerceAtLeast(0)
}

fun computeNewMessagesWhileScrolledUp(
    previousCount: Int,
    currentCount: Int,
    isAtBottom: Boolean,
    currentPendingNew: Int
): Int {
    if (isAtBottom) return 0
    val delta = (currentCount - previousCount).coerceAtLeast(0)
    return (currentPendingNew + delta).coerceAtLeast(0)
}

fun formatScrollToBottomBadge(newMessageCount: Int): String {
    if (newMessageCount <= 0) return ""
    return if (newMessageCount > 99) "+99" else "+$newMessageCount"
}

@Composable
fun ScrollToBottomFab(
    visible: Boolean,
    newMessageCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badge = formatScrollToBottomBadge(newMessageCount)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (badge.isNotEmpty()) {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.jump_to_latest),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            SmallFloatingActionButton(
                onClick = onClick,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.jump_to_latest)
                )
            }
        }
    }
}