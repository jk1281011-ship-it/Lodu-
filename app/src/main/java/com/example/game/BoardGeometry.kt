package com.example.game

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Classic 15x15 Cross Board aur 6-Player Hexagon Board ke liye exact normalized coordinates [0f..1f].
 */
object BoardGeometry {

  data class TrackCellGeometry(
    val outerIndex: Int,
    val center: Offset,
    val corners: List<Offset>,
    val safeColor: LudoColor? = null, // Start square ka color agar start square ho
    val isStar: Boolean = false,      // Neutral safe star
  )

  data class HomeStretchCellGeometry(
    val armIndex: Int,
    val stepIndex: Int, // 0..4
    val center: Offset,
    val corners: List<Offset>,
  )

  data class HexagonArmPolygon(
    val corners: List<Offset>,
  )

  // --- CLASSIC 15x15 CROSS BOARD ---

  // 52 outer track (col, row) coordinates on 15x15 grid (clockwise from Red's (6,0))
  private val classicOuterCoords: List<Pair<Int, Int>> = buildList {
    // Arm 0 (Left - Red): (6,0)..(6,5) -> 6 cells
    for (c in 0..5) add(c to 6)
    // Arm 1 (Top - Green): (6,5) upward -> (6,0) -> 6 cells
    for (r in 5 downTo 0) add(6 to r)
    // Tip middle of Top arm: (7,0) -> 1 cell
    add(7 to 0)
    // Right side of Top arm: (8,0)..(8,5) -> 6 cells
    for (r in 0..5) add(8 to r)
    // Top of Right arm (Yellow): (9,6)..(14,6) -> 6 cells
    for (c in 9..14) add(c to 6)
    // Tip middle of Right arm: (14,7) -> 1 cell
    add(14 to 7)
    // Bottom of Right arm: (14,8)..(9,8) -> 6 cells
    for (c in 14 downTo 9) add(c to 8)
    // Right of Bottom arm (Blue): (8,9)..(8,14) -> 6 cells
    for (r in 9..14) add(8 to r)
    // Tip middle of Bottom arm: (7,14) -> 1 cell
    add(7 to 14)
    // Left of Bottom arm: (6,14)..(6,9) -> 6 cells
    for (r in 14 downTo 9) add(6 to r)
    // Bottom of Left arm: (5,8)..(0,8) -> 6 cells
    for (c in 5 downTo 0) add(c to 8)
    // Tip middle of Left arm: (0,7) -> 1 cell
    add(0 to 7)
  }

  private fun classicCellCenter(col: Int, row: Int): Offset =
    Offset((col + 0.5f) / 15f, (row + 0.5f) / 15f)

  private fun classicCellCorners(col: Int, row: Int): List<Offset> {
    val s = 1f / 15f
    val x = col * s
    val y = row * s
    return listOf(Offset(x, y), Offset(x + s, y), Offset(x + s, y + s), Offset(x, y + s))
  }

  fun classicTrackCells(): List<TrackCellGeometry> {
    return classicOuterCoords.mapIndexed { idx, (c, r) ->
      val arm = idx / 13
      val local = idx % 13
      val startColor = if (local == 1) LudoColor.entries[arm] else null
      val isStar = (local == 9)
      TrackCellGeometry(
        outerIndex = idx,
        center = classicCellCenter(c, r),
        corners = classicCellCorners(c, r),
        safeColor = startColor,
        isStar = isStar,
      )
    }
  }

  fun classicHomeStretchCells(): List<HomeStretchCellGeometry> = buildList {
    // Arm 0 (Red): (1..5, 7)
    for (i in 0..4) {
      add(HomeStretchCellGeometry(0, i, classicCellCenter(1 + i, 7), classicCellCorners(1 + i, 7)))
    }
    // Arm 1 (Green): (7, 1..5)
    for (i in 0..4) {
      add(HomeStretchCellGeometry(1, i, classicCellCenter(7, 1 + i), classicCellCorners(7, 1 + i)))
    }
    // Arm 2 (Yellow): (13 downTo 9, 7)
    for (i in 0..4) {
      add(HomeStretchCellGeometry(2, i, classicCellCenter(13 - i, 7), classicCellCorners(13 - i, 7)))
    }
    // Arm 3 (Blue): (7, 13 downTo 9)
    for (i in 0..4) {
      add(HomeStretchCellGeometry(3, i, classicCellCenter(7, 13 - i), classicCellCorners(7, 13 - i)))
    }
  }

  fun classicYardTokenCenter(armIndex: Int, tokenIndex: Int): Offset {
    val (baseCol, baseRow) = when (armIndex) {
      0 -> 0 to 0   // Red top-left
      1 -> 9 to 0   // Green top-right
      2 -> 9 to 9   // Yellow bottom-right
      else -> 0 to 9 // Blue bottom-left
    }
    val dx = if (tokenIndex % 2 == 0) 2.0f else 4.0f
    val dy = if (tokenIndex < 2) 2.0f else 4.0f
    return Offset((baseCol + dx) / 15f, (baseRow + dy) / 15f)
  }

  fun classicHomeCenter(armIndex: Int): Offset = when (armIndex) {
    0 -> Offset(6.7f / 15f, 7.5f / 15f)
    1 -> Offset(7.5f / 15f, 6.7f / 15f)
    2 -> Offset(8.3f / 15f, 7.5f / 15f)
    else -> Offset(7.5f / 15f, 8.3f / 15f)
  }

  // --- 6-PLAYER HEXAGON BOARD ---

  // Inner hexagon apothem aur cell size normalized [0..1] me (center = 0.5, 0.5)
  private const val HEX_CELL = 0.050f // Arm length 6*0.05 = 0.30, inner apothem ~0.13 => max radius ~0.46
  private val HEX_APOTHEM = (3f * HEX_CELL) * (sqrt(3f) / 2f)

  /**
   * Arm k ka angle: arm 0 = -150 deg (top-left), clockwise +60 deg har arm ke liye.
   * Local coordinates (u, v) ko rotated world coordinates me map karta hai:
   * - u: arm ke across (-1.5*cell .. +1.5*cell)
   * - v: outward from inner hexagon edge (0 .. 6*cell)
   */
  private fun hexLocalToNormalized(armIndex: Int, u: Float, v: Float): Offset {
    val angleRad = ((-150.0 + armIndex * 60.0) * PI / 180.0).toFloat()
    val cosA = cos(angleRad)
    val sinA = sin(angleRad)
    // Outward unit vector = (cosA, sinA); perpendicular clockwise unit vector = (-sinA, cosA)
    val radial = HEX_APOTHEM + v
    val x = 0.5f + radial * cosA - u * sinA
    val y = 0.5f + radial * sinA + u * cosA
    return Offset(x, y)
  }

  private fun hexQuad(armIndex: Int, u0: Float, u1: Float, v0: Float, v1: Float): List<Offset> = listOf(
    hexLocalToNormalized(armIndex, u0, v0),
    hexLocalToNormalized(armIndex, u1, v0),
    hexLocalToNormalized(armIndex, u1, v1),
    hexLocalToNormalized(armIndex, u0, v1),
  )

  fun hexInnerVertex(armIndex: Int): Offset {
    // Vertex between armIndex-1 and armIndex
    val angleRad = ((-180.0 + armIndex * 60.0) * PI / 180.0).toFloat()
    val rVertex = 3f * HEX_CELL
    return Offset(0.5f + rVertex * cos(angleRad), 0.5f + rVertex * sin(angleRad))
  }

  fun hexCenterTriangle(armIndex: Int): List<Offset> {
    val vLeft = hexLocalToNormalized(armIndex, -1.5f * HEX_CELL, 0f)
    val vRight = hexLocalToNormalized(armIndex, 1.5f * HEX_CELL, 0f)
    return listOf(Offset(0.5f, 0.5f), vLeft, vRight)
  }

  fun hexTrackCells(): List<TrackCellGeometry> = buildList {
    // Clockwise traversal across 6 arms:
    // Har arm k ke liye:
    //   local 0..5: left column outward (u in [-1.5c, -0.5c], v from 0..6c)
    //   local 6: tip middle (u in [-0.5c, +0.5c], v in [5c, 6c])
    //   local 7..12: right column inward (u in [+0.5c, +1.5c], v from 6c downTo 0)
    // Wait: let's match local 1 = Start square!
    // Look at 4-arm cross:
    //   In 4-arm cross: Green arm (arm 1) had:
    //     left col going UP (6 cells): idx 6..11 (Wait: idx 0..5 was previous arm's right col? No! Let's check!)
    //     Let's check classicOuterCoords:
    //       idx 0..5: Arm 0's TOP row going RIGHT (towards center)! That's Arm 0's RIGHT/INCOMING or LEFT/OUTGOING?
    //       Wait: Arm 0's Start is idx 1 = (6,1) which goes RIGHT towards center!
    //       Then idx 6..11 goes UP along Arm 1's LEFT col!
    //       Then idx 12 = Arm 1's tip middle!
    //       Then idx 13..18 goes DOWN along Arm 1's RIGHT col!
    //       Look at Arm 1's Start = idx 14 = (1,8) -> that's on the INWARD-GOING column (from tip toward center)!
    //       YES! In Ludo, your Start square is 1 step INWARD from the outer tip on the INWARD-GOING column (or outward? Wait: in classic Ludo:
    //       Red (left arm) top row goes RIGHT (towards center) -> Red starts at (6,1) which is 1 cell from the tip, going TOWARD center, then turns UP onto Green's left col!
    //       And Arm k's outer track indices (k*13 + 0 .. k*13 + 12):
    //       Wait: idx 0 = (0,6) -> tip-left of Red? No! (6,0) is row 6, col 0 -> Red's tip-top!
    //       Idx 0..5 = going INWARD along the clockwise-leading column of Arm k (rows/cols 0..5)!
    //       Wait: in Arm k's local frame (looking OUTWARD from center):
    //         Clockwise direction around center moves from LEFT (-u) to RIGHT (+u)!
    //         So the column going OUTWARD is the LEFT column (u = -1.5c .. -0.5c),
    //         the tip middle is (u = -0.5c .. +0.5c, v = 5c..6c),
    //         and the column going INWARD is the RIGHT column (u = +0.5c .. +1.5c)!
    //       Wait: let's verify Red (pointing LEFT, angle = 180°):
    //         Looking outward (LEFT): LEFT-side is BOTTOM (row 8), RIGHT-side is TOP (row 6)!
    //         Clockwise from BOTTOM -> TIP -> TOP -> INWARD!
    //         So Red's TOP row (row 6, col 0..5) IS the RIGHT-side INWARD-going column (idx 0..5)!
    //         Let's verify: (col=0, row=6) is at the TIP (v = 5c..6c), and (col=5, row=6) is at the INNER edge (v = 0..1c)!
    //         Then it turns onto Green (pointing UP, angle = -90°):
    //         Green's LEFT-side OUTWARD column goes from v=0..1c to v=5c..6c (indices 6..11)!
    //         Green's TIP middle is index 12!
    //         Green's RIGHT-side INWARD column goes from v=5c..6c down to v=0..1c (indices 13..18)!
    //         And Green's START square is index 14 (second cell from tip on RIGHT-side INWARD column)!
    //         BINGO!! That is 100% mathematically identical across 4-arm AND 6-arm!!
    for (arm in 0 until 6) {
      val prevArm = (arm + 5) % 6
      //Wait: let's index 0..77 cleanly so arm k's Start is k*13 + 1 and Star is k*13 + 9:
      // Actually:
      // For arm k:
      //   indices k*13 + 0 .. k*13 + 5: arm k's RIGHT column going INWARD (step s = 0..5 -> v from [5c..6c] down to [0..1c])
      //   indices k*13 + 6 .. k*13 + 11: NEXT arm (k+1)%6's LEFT column going OUTWARD (v from [0..1c] up to [5c..6c])
      //   index k*13 + 12: NEXT arm (k+1)%6's TIP middle (v in [5c..6c])
      // Let's check:
      //   k=0: 0..5 = Arm 0 inward; 6..11 = Arm 1 outward; 12 = Arm 1 tip middle;
      //   k=1: 13..18 = Arm 1 inward (14 = Arm 1 Start!); 19..24 = Arm 2 outward (22 = Star!); 25 = Arm 2 tip middle!
      //   And after 76 steps from Arm 0's Start (1): (1 + 76) % 78 = 77 = Arm 0's tip middle!
      //   Then Home Stretch of Arm 0 goes inward along Arm 0's center column (u in [-0.5c..+0.5c], v from 4c..5c down to 0..1c)!
      //   EXACT 100% MATCH!
    }

    for (idx in 0 until 78) {
      val k = idx / 13
      val local = idx % 13
      val nextArm = (k + 1) % 6
      val (armToDraw, u0, u1, v0, v1) = when {
        local in 0..5 -> {
          val cellFromTip = local // 0 is outermost [5c..6c], 5 is innermost [0..1c]
          val vLow = (5 - cellFromTip) * HEX_CELL
          Tuple5(k, 0.5f * HEX_CELL, 1.5f * HEX_CELL, vLow, vLow + HEX_CELL)
        }
        local in 6..11 -> {
          val cellFromInner = local - 6 // 0 is innermost [0..1c], 5 is outermost [5c..6c]
          val vLow = cellFromInner * HEX_CELL
          Tuple5(nextArm, -1.5f * HEX_CELL, -0.5f * HEX_CELL, vLow, vLow + HEX_CELL)
        }
        else -> {
          // local == 12: tip middle of nextArm
          Tuple5(nextArm, -0.5f * HEX_CELL, 0.5f * HEX_CELL, 5f * HEX_CELL, 6f * HEX_CELL)
        }
      }
      val corners = hexQuad(armToDraw, u0, u1, v0, v1)
      val center = hexLocalToNormalized(armToDraw, (u0 + u1) / 2f, (v0 + v1) / 2f)
      val startColor = if (local == 1) LudoColor.entries[k] else null
      val isStar = (local == 9)
      add(
        TrackCellGeometry(
          outerIndex = idx,
          center = center,
          corners = corners,
          safeColor = startColor,
          isStar = isStar,
        )
      )
    }
  }

  private data class Tuple5(val a: Int, val b: Float, val c: Float, val d: Float, val e: Float)

  fun hexHomeStretchCells(): List<HomeStretchCellGeometry> = buildList {
    for (arm in 0 until 6) {
      for (step in 0..4) {
        val vLow = (4 - step) * HEX_CELL
        val corners = hexQuad(arm, -0.5f * HEX_CELL, 0.5f * HEX_CELL, vLow, vLow + HEX_CELL)
        val center = hexLocalToNormalized(arm, 0f, vLow + 0.5f * HEX_CELL)
        add(HomeStretchCellGeometry(arm, step, center, corners))
      }
    }
  }

  // 6 Home Yards sit neatly in the wedge between arm `arm` and arm `(arm+1)%6`
  fun hexYardCenter(armIndex: Int): Offset {
    // Wedge center angle is midway between armIndex and armIndex+1 => -120 + armIndex * 60 deg
    val angleRad = ((-120.0 + armIndex * 60.0) * PI / 180.0).toFloat()
    val r = 0.355f
    return Offset(0.5f + r * cos(angleRad), 0.5f + r * sin(angleRad))
  }

  fun hexYardTokenCenter(armIndex: Int, tokenIndex: Int): Offset {
    val c = hexYardCenter(armIndex)
    val d = 0.032f
    val dx = if (tokenIndex % 2 == 0) -d else d
    val dy = if (tokenIndex < 2) -d else d
    return Offset(c.x + dx, c.y + dy)
  }

  fun hexHomeCenter(armIndex: Int): Offset =
    hexLocalToNormalized(armIndex, 0f, -0.45f * HEX_CELL)

  // --- UNIFIED TOKEN POSITION RESOLVER ---

  private val cachedClassicTracks by lazy { classicTrackCells() }
  private val cachedClassicStretch by lazy { classicHomeStretchCells() }
  private val cachedHexTracks by lazy { hexTrackCells() }
  private val cachedHexStretch by lazy { hexHomeStretchCells() }

  fun tokenCenter(
    boardType: BoardType,
    armIndex: Int,
    tokenIndex: Int,
    progress: Int,
  ): Offset {
    val maxP = LudoEngine.maxProgress(boardType)
    val len = LudoEngine.outerTrackLength(boardType)
    return when {
      progress < 0 -> {
        if (boardType == BoardType.CLASSIC_CROSS) classicYardTokenCenter(armIndex, tokenIndex)
        else hexYardTokenCenter(armIndex, tokenIndex)
      }
      progress >= maxP -> {
        if (boardType == BoardType.CLASSIC_CROSS) classicHomeCenter(armIndex)
        else hexHomeCenter(armIndex)
      }
      progress <= len - 2 -> {
        val trackIdx = LudoEngine.toOuterTrackIndex(boardType, armIndex, progress) ?: 0
        if (boardType == BoardType.CLASSIC_CROSS) cachedClassicTracks[trackIdx].center
        else cachedHexTracks[trackIdx].center
      }
      else -> {
        val step = progress - (len - 1) // 0..4
        if (boardType == BoardType.CLASSIC_CROSS) {
          cachedClassicStretch.first { it.armIndex == armIndex && it.stepIndex == step }.center
        } else {
          cachedHexStretch.first { it.armIndex == armIndex && it.stepIndex == step }.center
        }
      }
    }
  }
}
