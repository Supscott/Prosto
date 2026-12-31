package com.jestk.browser.ui.views

import com.jestk.browser.ui.skin.contrastBetween
import androidx.compose.ui.graphics.RectangleShape
import com.jestk.browser.ui.skin.skinBox
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.SkinCardColors
import com.jestk.browser.ui.skin.FrameKind
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The one thing the scene of Home shows: an event, or the blocker while there is none. */
internal enum class HomeStage { TUTORIAL, DOWNLOAD, UPDATE, FEEDBACK, TIP, BLOCKER, NONE }

private const val MIN_SHAPE_CONTRAST = 1.5f

/** The first event in this order holds the later ones back. Over a wallpaper the blocker is only a line, so the photo stays clear. */
internal fun homeStage(
    showTutorial: Boolean,
    showDownload: Boolean,
    showUpdate: Boolean,
    showFeedback: Boolean,
    showTip: Boolean,
    hasBlockerStats: Boolean,
    hasWallpaper: Boolean,
): HomeStage =
    when {
        showTutorial -> HomeStage.TUTORIAL
        showDownload -> HomeStage.DOWNLOAD
        showUpdate -> HomeStage.UPDATE
        showFeedback -> HomeStage.FEEDBACK
        showTip -> HomeStage.TIP
        hasBlockerStats && !hasWallpaper -> HomeStage.BLOCKER
        else -> HomeStage.NONE
    }

/** A circle with [bumps] soft waves along its edge. */
internal class CookieShape(private val bumps: Int) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val base = minOf(size.width, size.height) / 2f / (1f + WAVE)
        for (step in 0 until STEPS) {
            val angle = 2 * PI * step / STEPS
            val radius = base * (1 + WAVE * cos(bumps * angle))
            val x = (size.width / 2 + radius * cos(angle)).toFloat()
            val y = (size.height / 2 + radius * sin(angle)).toFloat()
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private companion object {
        const val WAVE = 0.055f
        const val STEPS = 180
    }
}

private const val ENTER_TURN = -50f

/** Swaps what is on the scene: the new content grows in while its shapes turn into place by the angle in `turn`. */
@Composable
internal fun HomeStageSwitcher(
    stage: HomeStage,
    modifier: Modifier = Modifier,
    content: @Composable (stage: HomeStage, turn: () -> Float) -> Unit,
) {
    AnimatedContent(
        targetState = stage,
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut() },
        contentAlignment = Alignment.Center,
        label = "HomeStage",
        modifier = modifier,
    ) { shown ->
        val turn by transition.animateFloat(label = "HomeStageTurn") { if (it == EnterExitState.Visible) 0f else ENTER_TURN }
        content(shown) { turn }
    }
}

private val BlockerShapeSize = 168.dp

/** What Prosto has blocked, as two shapes. */
@Composable
internal fun HomeBlockerStage(
    blockedAds: Long,
    blockedTrackers: Long,
    modifier: Modifier = Modifier,
    turn: () -> Float = { 0f },
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().testTag("home_blocker"),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BlockerShape(
            count = formatStatCount(blockedAds),
            label = stringResource(R.string.home_stage_ads),
            bumps = 9,
            color = colors.surfaceContainerLowest,
            contentColor = colors.onSurface,
            turn = turn,
            modifier = Modifier.weight(1f, fill = false),
        )
        BlockerShape(
            count = formatStatCount(blockedTrackers),
            label = stringResource(R.string.home_stage_trackers),
            bumps = 6,
            color = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
            turn = turn,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun BlockerShape(
    count: String,
    label: String,
    bumps: Int,
    color: Color,
    contentColor: Color,
    turn: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(BlockerShapeSize).semantics(mergeDescendants = true) {}, contentAlignment = Alignment.Center) {
        Box(Modifier.size(BlockerShapeSize).graphicsLayer { rotationZ = turn() }.background(color, CookieShape(bumps)))
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = count,
                style = LocalProstoTypography.current.headlineLg.copy(fontSize = 28.sp, lineHeight = 36.sp),
                color = contentColor,
                maxLines = 1,
            )
            Text(text = label, style = LocalProstoTypography.current.bodyMd, color = contentColor, maxLines = 1)
        }
    }
}

private val EventShapeSize = 88.dp

/** An event on the scene: a shape with an icon, what happened, one main action and a close button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeStageCard(
    icon: ImageVector,
    bumps: Int,
    shapeColor: Color,
    iconColor: Color,
    title: String,
    text: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    turn: () -> Float = { 0f },
    iconModifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
    dismissModifier: Modifier = Modifier,
    secondary: @Composable () -> Unit = {},
) {
    val typography = LocalProstoTypography.current
    val skin = currentSkin()
    SkinCardColors(skin) {
    Surface(
        shape = if (skin == null || skin.menu.kind == FrameKind.ROUND) RoundedCornerShape(HomeCardCorner) else RectangleShape,
        color = if (skin == null) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = if (skin == null) modifier else modifier.skinBox(skin.menu),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(modifier = Modifier.size(EventShapeSize), contentAlignment = Alignment.Center) {
                // A frame as pale as the card would hide the shape.
                val faint = skin != null && contrastBetween(shapeColor, skin.menu.fill) < MIN_SHAPE_CONTRAST
                val back = if (faint) MaterialTheme.colorScheme.primary else shapeColor
                val front = if (faint) MaterialTheme.colorScheme.onPrimary else iconColor
                Box(Modifier.size(EventShapeSize).graphicsLayer { rotationZ = turn() }.background(back, CookieShape(bumps)))
                Icon(imageVector = icon, contentDescription = null, tint = front, modifier = iconModifier.size(32.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = title, style = typography.bodyMd.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold))
                        Text(text = text, style = typography.bodyMd, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss, modifier = dismissModifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.dismiss),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Button(onClick = onAction, modifier = actionModifier.heightIn(min = 48.dp)) { StageButtonLabel(action) }
                    secondary()
                }
            }
        }
    }
    }
}

@Composable
internal fun StageTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) { StageButtonLabel(text) }
}

@Composable
private fun StageButtonLabel(text: String) {
    Text(text = text, style = LocalProstoTypography.current.bodyMd.copy(fontWeight = FontWeight.Medium))
}
