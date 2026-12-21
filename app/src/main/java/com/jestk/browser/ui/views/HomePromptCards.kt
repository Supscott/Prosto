package com.jestk.browser.ui.views

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R

@Composable
fun FeedbackPromptCard(
    onRateClick: () -> Unit,
    onSnoozeClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
    turn: () -> Float = { 0f },
) {
    HomeStageCard(
        icon = Icons.Default.Favorite,
        bumps = 6,
        shapeColor = MaterialTheme.colorScheme.tertiaryContainer,
        iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
        title = stringResource(R.string.feedback_card_title),
        text = stringResource(R.string.feedback_card_desc),
        action = stringResource(R.string.feedback_card_action_rate),
        onAction = onRateClick,
        onDismiss = onDismissClick,
        turn = turn,
        modifier = modifier,
        iconModifier = Modifier.testTag("feedback_card_icon"),
        actionModifier = Modifier.testTag("feedback_card_rate_button"),
        dismissModifier = Modifier.testTag("feedback_card_dismiss"),
        secondary = {
            StageTextButton(
                text = stringResource(R.string.feedback_card_action_later),
                onClick = onSnoozeClick,
                modifier = Modifier.testTag("feedback_card_later_button"),
            )
        },
    )
}
