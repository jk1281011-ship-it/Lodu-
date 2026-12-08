package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.LudoColor
import com.example.ui.theme.RoyalGold

/**
 * Interactive animated 3D-styled Ludo dice widget (1..6 pips).
 */
@Composable
fun DiceWidget(
  value: Int,
  isRolling: Boolean,
  canRoll: Boolean,
  activeColor: LudoColor,
  onRollClick: () -> Unit,
  size: Dp = 68.dp,
  modifier: Modifier = Modifier,
) {
  val rotation by animateFloatAsState(
    targetValue = if (isRolling) 360f else 0f,
    animationSpec = spring(dampingRatio = 0.45f, stiffness = 320f),
    label = "dice_spin",
  )
  val scale by animateFloatAsState(
    targetValue = if (isRolling) 1.15f else if (canRoll) 1.05f else 0.96f,
    animationSpec = spring(dampingRatio = 0.55f),
    label = "dice_scale",
  )

  val displayValue = value.coerceIn(1, 6)
  val borderColor = if (canRoll) RoyalGold else activeColor.primary.copy(alpha = 0.6f)

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .size(size)
      .scale(scale)
      .rotate(rotation)
      .shadow(if (canRoll) 12.dp else 4.dp, RoundedCornerShape(16.dp))
      .clip(RoundedCornerShape(16.dp))
      .background(
        brush = Brush.linearGradient(
          colors = listOf(Color(0xFFFFFFFF), Color(0xFFF3EFFA))
        )
      )
      .border(width = if (canRoll) 3.dp else 2.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
      .clickable(enabled = canRoll && !isRolling, onClick = onRollClick)
      .testTag("dice_roll_button")
      .semantics { contentDescription = "Roll dice, current value $displayValue" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size * 0.72f)) {
      val pipRadius = this.size.minDimension * 0.11f
      val c = this.size.width * 0.5f
      val lo = this.size.width * 0.22f
      val hi = this.size.width * 0.78f
      val pipColor = if (displayValue == 6) activeColor.primary else Color(0xFF1F1642)

      val pips = when (displayValue) {
        1 -> listOf(Offset(c, c))
        2 -> listOf(Offset(lo, lo), Offset(hi, hi))
        3 -> listOf(Offset(lo, lo), Offset(c, c), Offset(hi, hi))
        4 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(lo, hi), Offset(hi, hi))
        5 -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(c, c), Offset(lo, hi), Offset(hi, hi))
        else -> listOf(Offset(lo, lo), Offset(hi, lo), Offset(lo, c), Offset(hi, c), Offset(lo, hi), Offset(hi, hi))
      }

      pips.forEach { pos ->
        drawCircle(color = pipColor, radius = pipRadius, center = pos)
      }
    }
  }
}
