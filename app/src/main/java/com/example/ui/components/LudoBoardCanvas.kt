package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.game.BoardGeometry
import com.example.game.BoardType
import com.example.game.LudoColor
import com.example.game.LudoEngine
import com.example.game.LudoGameState
import com.example.game.MoveOption
import com.example.ui.theme.BoardBorderDark
import com.example.ui.theme.BoardTileCream
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SafeStarGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class RenderedToken(
  val seatIndex: Int,
  val tokenIndex: Int,
  val color: LudoColor,
  val centerPx: Offset,
  val isMovable: Boolean,
  val isHome: Boolean,
)

/**
 * Classic 15x15 Cross Board (2/4 players) aur Hexagon Board (6 players) renderer.
 * Valid movable tokens par golden pulse ring dikhata hai aur tap se move select karta hai.
 */
@Composable
fun LudoBoardCanvas(
  gameState: LudoGameState,
  validMoves: List<MoveOption>,
  canInteract: Boolean,
  onTokenTapped: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val validTokenSet = remember(validMoves) { validMoves.map { it.tokenIndex }.toSet() }
  val pulseTransition = rememberInfiniteTransition(label = "token_pulse")
  val pulseScale by pulseTransition.animateFloat(
    initialValue = 1.0f,
    targetValue = 1.38f,
    animationSpec = infiniteRepeatable(
      animation = tween(650, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_scale",
  )

  val classicTracks = remember { BoardGeometry.classicTrackCells() }
  val classicStretch = remember { BoardGeometry.classicHomeStretchCells() }
  val hexTracks = remember { BoardGeometry.hexTrackCells() }
  val hexStretch = remember { BoardGeometry.hexHomeStretchCells() }

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .aspectRatio(1f)
      .shadow(16.dp, RoundedCornerShape(20.dp))
      .clip(RoundedCornerShape(20.dp))
      .background(BoardTileCream)
      .border(3.dp, RoyalGold.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
      .semantics { contentDescription = "Ludo game board" }
      .pointerInput(gameState, validTokenSet, canInteract) {
        detectTapGestures { tapOffset ->
          if (!canInteract || validTokenSet.isEmpty()) return@detectTapGestures
          val w = size.width.toFloat()
          val h = size.height.toFloat()
          val activeSeat = gameState.seats.getOrNull(gameState.currentTurnSeat) ?: return@detectTapGestures
          val tokens = computeRenderedTokens(gameState, validTokenSet, w, h)
          val hitThreshold = w * 0.065f
          val bestMatch = tokens
            .filter { it.seatIndex == activeSeat.seatIndex && it.isMovable }
            .minByOrNull { hypot(it.centerPx.x - tapOffset.x, it.centerPx.y - tapOffset.y) }
          if (bestMatch != null && hypot(bestMatch.centerPx.x - tapOffset.x, bestMatch.centerPx.y - tapOffset.y) <= hitThreshold) {
            onTokenTapped(bestMatch.tokenIndex)
          }
        }
      }
  ) {
    val w = size.width
    val h = size.height

    if (gameState.boardType == BoardType.CLASSIC_CROSS) {
      drawClassicBoard(w, h, classicTracks, classicStretch)
    } else {
      drawHexagonBoard(w, h, hexTracks, hexStretch)
    }

    // Tokens draw karo (movable tokens sabse upar taaki tap aur highlight clear rahe)
    val rendered = computeRenderedTokens(gameState, validTokenSet, w, h)
    val sorted = rendered.sortedBy { if (it.isMovable) 1 else 0 }
    val baseRadius = if (gameState.boardType == BoardType.CLASSIC_CROSS) w * 0.025f else w * 0.020f

    sorted.forEach { token ->
      val r = if (token.isHome) baseRadius * 0.68f else baseRadius
      if (token.isMovable && canInteract) {
        drawCircle(
          color = RoyalGold.copy(alpha = 0.45f),
          radius = r * pulseScale * 1.32f,
          center = token.centerPx,
        )
        drawCircle(
          color = Color.White,
          radius = r * 1.24f,
          center = token.centerPx,
          style = Stroke(width = 3.dp.toPx()),
        )
      }
      // Glossy 3D-styled Ludo pawn disc
      drawCircle(
        color = Color.Black.copy(alpha = 0.25f),
        radius = r,
        center = Offset(token.centerPx.x, token.centerPx.y + r * 0.16f),
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(Color.White, token.color.primary, token.color.primary.copy(alpha = 0.85f)),
          center = Offset(token.centerPx.x - r * 0.28f, token.centerPx.y - r * 0.28f),
          radius = r * 1.4f,
        ),
        radius = r,
        center = token.centerPx,
      )
      drawCircle(
        color = Color.White,
        radius = r,
        center = token.centerPx,
        style = Stroke(width = 1.6.dp.toPx()),
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.88f),
        radius = r * 0.36f,
        center = token.centerPx,
      )
    }
  }
}

private fun computeRenderedTokens(
  gameState: LudoGameState,
  validTokenSet: Set<Int>,
  width: Float,
  height: Float,
): List<RenderedToken> {
  val maxP = LudoEngine.maxProgress(gameState.boardType)
  val raw = mutableListOf<RenderedToken>()

  // Group non-yard, non-home tokens by exact normalized cell key so overlapping pawns spread neatly
  val cellMap = mutableMapOf<String, MutableList<Pair<Int, Int>>>()
  gameState.seats.forEach { seat ->
    seat.tokens.forEachIndexed { tokenIdx, prog ->
      if (prog in 0 until maxP) {
        val pos = BoardGeometry.tokenCenter(gameState.boardType, seat.armIndex, tokenIdx, prog)
        val key = "${(pos.x * 200).toInt()}_${(pos.y * 200).toInt()}"
        cellMap.getOrPut(key) { mutableListOf() }.add(seat.seatIndex to tokenIdx)
      }
    }
  }

  gameState.seats.forEach { seat ->
    seat.tokens.forEachIndexed { tokenIdx, prog ->
      val norm = BoardGeometry.tokenCenter(gameState.boardType, seat.armIndex, tokenIdx, prog)
      val offsetNorm = if (prog in 0 until maxP) {
        val key = "${(norm.x * 200).toInt()}_${(norm.y * 200).toInt()}"
        val stack = cellMap[key] ?: emptyList()
        if (stack.size > 1) {
          val idxInStack = stack.indexOf(seat.seatIndex to tokenIdx).coerceAtLeast(0)
          val angle = (idxInStack * 2.0 * PI / stack.size).toFloat()
          val spread = if (gameState.boardType == BoardType.CLASSIC_CROSS) 0.011f else 0.0085f
          Offset(norm.x + spread * cos(angle), norm.y + spread * sin(angle))
        } else norm
      } else if (prog >= maxP) {
        val angle = (tokenIdx * 2.0 * PI / 4.0).toFloat()
        Offset(norm.x + 0.012f * cos(angle), norm.y + 0.012f * sin(angle))
      } else norm

      raw.add(
        RenderedToken(
          seatIndex = seat.seatIndex,
          tokenIndex = tokenIdx,
          color = seat.color,
          centerPx = Offset(offsetNorm.x * width, offsetNorm.y * height),
          isMovable = seat.seatIndex == gameState.currentTurnSeat && tokenIdx in validTokenSet,
          isHome = prog >= maxP,
        )
      )
    }
  }
  return raw
}

private fun DrawScope.drawClassicBoard(
  w: Float,
  h: Float,
  tracks: List<BoardGeometry.TrackCellGeometry>,
  stretches: List<BoardGeometry.HomeStretchCellGeometry>,
) {
  val cellW = w / 15f
  val cellH = h / 15f

  // 1. Track tiles
  tracks.forEach { cell ->
    val tl = Offset(cell.corners[0].x * w, cell.corners[0].y * h)
    val sz = Size(cellW, cellH)
    val fill = cell.safeColor?.primary ?: BoardTileCream
    drawRect(color = fill, topLeft = tl, size = sz)
    drawRect(color = BoardBorderDark.copy(alpha = 0.35f), topLeft = tl, size = sz, style = Stroke(width = 1.dp.toPx()))
    if (cell.isStar || cell.safeColor != null) {
      drawStar(
        center = Offset(cell.center.x * w, cell.center.y * h),
        radius = cellW * 0.32f,
        color = if (cell.safeColor != null) Color.White.copy(alpha = 0.9f) else SafeStarGold,
      )
    }
  }

  // 2. Home stretch tiles
  stretches.forEach { cell ->
    val tl = Offset(cell.corners[0].x * w, cell.corners[0].y * h)
    val sz = Size(cellW, cellH)
    drawRect(color = LudoColor.entries[cell.armIndex].primary, topLeft = tl, size = sz)
    drawRect(color = BoardBorderDark.copy(alpha = 0.35f), topLeft = tl, size = sz, style = Stroke(width = 1.dp.toPx()))
  }

  // 3. Four corner Home Yards
  val yardSpecs = listOf(
    Triple(0f, 0f, LudoColor.RED),
    Triple(9f * cellW, 0f, LudoColor.GREEN),
    Triple(9f * cellW, 9f * cellH, LudoColor.YELLOW),
    Triple(0f, 9f * cellH, LudoColor.BLUE),
  )
  yardSpecs.forEachIndexed { armIdx, (x, y, ludoColor) ->
    drawRect(color = ludoColor.primary, topLeft = Offset(x, y), size = Size(6f * cellW, 6f * cellH))
    drawRect(color = BoardBorderDark, topLeft = Offset(x, y), size = Size(6f * cellW, 6f * cellH), style = Stroke(width = 2.dp.toPx()))
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(x + cellW * 0.95f, y + cellH * 0.95f),
      size = Size(4.1f * cellW, 4.1f * cellH),
      cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
    )
    for (t in 0..3) {
      val norm = BoardGeometry.classicYardTokenCenter(armIdx, t)
      drawCircle(
        color = ludoColor.tint,
        radius = cellW * 0.52f,
        center = Offset(norm.x * w, norm.y * h),
      )
      drawCircle(
        color = ludoColor.primary,
        radius = cellW * 0.52f,
        center = Offset(norm.x * w, norm.y * h),
        style = Stroke(width = 2.dp.toPx()),
      )
    }
  }

  // 4. Center Finish Triangles (6..9, 6..9)
  val cx = 7.5f * cellW
  val cy = 7.5f * cellH
  val x0 = 6f * cellW
  val y0 = 6f * cellH
  val x1 = 9f * cellW
  val y1 = 9f * cellH
  val triList = listOf(
    Triple(Offset(x0, y0), Offset(x0, y1), LudoColor.RED.primary),
    Triple(Offset(x0, y0), Offset(x1, y0), LudoColor.GREEN.primary),
    Triple(Offset(x1, y0), Offset(x1, y1), LudoColor.YELLOW.primary),
    Triple(Offset(x0, y1), Offset(x1, y1), LudoColor.BLUE.primary),
  )
  triList.forEach { (p1, p2, col) ->
    val path = Path().apply {
      moveTo(cx, cy)
      lineTo(p1.x, p1.y)
      lineTo(p2.x, p2.y)
      close()
    }
    drawPath(path, color = col)
    drawPath(path, color = BoardBorderDark, style = Stroke(width = 1.5.dp.toPx()))
  }
  drawCircle(color = RoyalGold, radius = cellW * 0.42f, center = Offset(cx, cy))
  drawStar(center = Offset(cx, cy), radius = cellW * 0.30f, color = RoyalIndigoDark)
}

private fun DrawScope.drawHexagonBoard(
  w: Float,
  h: Float,
  tracks: List<BoardGeometry.TrackCellGeometry>,
  stretches: List<BoardGeometry.HomeStretchCellGeometry>,
) {
  // Subtle royal velvet backdrop behind hexagon
  drawRect(
    brush = Brush.radialGradient(
      colors = listOf(Color(0xFF2B1F5C), Color(0xFF150E36)),
      center = Offset(w / 2f, h / 2f),
      radius = w * 0.65f,
    )
  )

  // 1. 6 Home Yards nestled cleanly between the 6 arms
  for (arm in 0 until 6) {
    val ludoColor = LudoColor.entries[arm]
    val centerNorm = BoardGeometry.hexYardCenter(arm)
    val cPx = Offset(centerNorm.x * w, centerNorm.y * h)
    val yardRadius = w * 0.088f
    drawCircle(color = ludoColor.primary, radius = yardRadius, center = cPx)
    drawCircle(color = Color.White, radius = yardRadius * 0.80f, center = cPx)
    drawCircle(color = BoardBorderDark, radius = yardRadius, center = cPx, style = Stroke(width = 2.dp.toPx()))

    for (t in 0..3) {
      val slotNorm = BoardGeometry.hexYardTokenCenter(arm, t)
      val slotPx = Offset(slotNorm.x * w, slotNorm.y * h)
      drawCircle(color = ludoColor.tint, radius = w * 0.022f, center = slotPx)
      drawCircle(color = ludoColor.primary, radius = w * 0.022f, center = slotPx, style = Stroke(width = 1.6.dp.toPx()))
    }
  }

  // 2. 78 Outer Track polygons
  tracks.forEach { cell ->
    val path = Path().apply {
      cell.corners.forEachIndexed { idx, pt ->
        val px = Offset(pt.x * w, pt.y * h)
        if (idx == 0) moveTo(px.x, px.y) else lineTo(px.x, px.y)
      }
      close()
    }
    val fill = cell.safeColor?.primary ?: BoardTileCream
    drawPath(path, color = fill)
    drawPath(path, color = BoardBorderDark.copy(alpha = 0.45f), style = Stroke(width = 1.dp.toPx()))

    if (cell.isStar || cell.safeColor != null) {
      drawStar(
        center = Offset(cell.center.x * w, cell.center.y * h),
        radius = w * 0.017f,
        color = if (cell.safeColor != null) Color.White.copy(alpha = 0.92f) else SafeStarGold,
      )
    }
  }

  // 3. 30 Home Stretch polygons
  stretches.forEach { cell ->
    val path = Path().apply {
      cell.corners.forEachIndexed { idx, pt ->
        val px = Offset(pt.x * w, pt.y * h)
        if (idx == 0) moveTo(px.x, px.y) else lineTo(px.x, px.y)
      }
      close()
    }
    drawPath(path, color = LudoColor.entries[cell.armIndex].primary)
    drawPath(path, color = BoardBorderDark.copy(alpha = 0.45f), style = Stroke(width = 1.dp.toPx()))
  }

  // 4. Center 6 Finish Triangles
  for (arm in 0 until 6) {
    val tri = BoardGeometry.hexCenterTriangle(arm)
    val path = Path().apply {
      tri.forEachIndexed { idx, pt ->
        val px = Offset(pt.x * w, pt.y * h)
        if (idx == 0) moveTo(px.x, px.y) else lineTo(px.x, px.y)
      }
      close()
    }
    drawPath(path, color = LudoColor.entries[arm].primary)
    drawPath(path, color = BoardBorderDark, style = Stroke(width = 1.4.dp.toPx()))
  }

  val centerPx = Offset(w * 0.5f, h * 0.5f)
  drawCircle(color = RoyalGold, radius = w * 0.032f, center = centerPx)
  drawStar(center = centerPx, radius = w * 0.022f, color = RoyalIndigoDark)
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
  val path = Path()
  val innerRadius = radius * 0.45f
  for (i in 0 until 10) {
    val angle = (-PI / 2.0 + i * PI / 5.0).toFloat()
    val r = if (i % 2 == 0) radius else innerRadius
    val x = center.x + r * cos(angle)
    val y = center.y + r * sin(angle)
    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
  }
  path.close()
  drawPath(path, color = color)
}
