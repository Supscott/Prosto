package com.jestk.browser.ui.views

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R

/**
 * First-run card on the scene that opens the Stories-style tour. Disappears once the tour is finished
 * or dismissed; the tour stays available from Settings.
 */
@Composable
internal fun TutorialCard(
    onStartClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    turn: () -> Float = { 0f },
) {
    HomeStageCard(
        icon = Icons.Default.PlayArrow,
        bumps = 12,
        shapeColor = MaterialTheme.colorScheme.primaryContainer,
        iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        title = stringResource(R.string.home_tutorial_card_title),
        text = stringResource(R.string.home_tutorial_card_desc),
        action = stringResource(R.string.home_tutorial_card_action),
        onAction = onStartClick,
        onDismiss = onDismissClick,
        turn = turn,
        modifier = modifier.testTag("tutorial_card").clickable(onClick = onStartClick),
    )
}
