package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.app.data.ScramblerCubeStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal const val CUBE_3D_GRID_SIZE: Int = 3
internal const val CUBE_3D_CUBIE_COUNT: Int = 27
internal const val CUBE_3D_STICKER_COUNT: Int = 54
internal const val CUBE_3D_FLOATS_PER_VERTEX: Int = 13

internal const val CUBE_3D_CUBIE_GAP: Float = 0.016f
internal const val CUBE_3D_CUBIE_SIZE: Float =
  (2f - CUBE_3D_CUBIE_GAP * (CUBE_3D_GRID_SIZE - 1)) / CUBE_3D_GRID_SIZE
internal const val CUBE_3D_CUBIE_HALF: Float = CUBE_3D_CUBIE_SIZE / 2f
internal const val CUBE_3D_CUBIE_PITCH: Float = CUBE_3D_CUBIE_SIZE + CUBE_3D_CUBIE_GAP
internal const val CUBE_3D_BEVEL_SIZE: Float = CUBE_3D_CUBIE_HALF * 0.10f
internal const val CUBE_3D_CORE_RADIUS: Float = 0.92f
private const val CUBE_3D_CORE_STACKS: Int = 18
private const val CUBE_3D_CORE_SECTORS: Int = 24

internal const val CUBE_3D_STICKER_HEIGHT: Float = 0.014f
internal const val CUBE_3D_STICKER_BASE_LIFT: Float = 0.001f
internal const val CUBE_3D_STICKER_BEVEL_INSET: Float = 0.009f
internal const val CUBE_3D_STICKER_CORNER_SEGMENTS: Int = 5

internal const val CUBE_3D_MATERIAL_PLASTIC: Float = 0f
internal const val CUBE_3D_MATERIAL_STICKER: Float = 1f
internal const val CUBE_3D_MATERIAL_CORE: Float = 2f
internal const val CUBE_3D_MATERIAL_STICKERLESS: Float = 3f

/**
 * Pure Kotlin indexed triangle mesh for the 3D Rubik's cube.
 *
 * Each vertex packs 13 floats: `position (x, y, z)`, `normal (nx, ny, nz)`, `materialId` (`0f` =
 * satin dark plastic, `1f` = vinyl/frosted sticker, `2f` = deep matte inner core, `3f` = satin
 * molded ABS stickerless body/bevel), up to three `stickerSlots (s0, s1, s2)` (`0..53` for active
 * sticker color lookup, `-1f` when unused), and `cubieGrid (gx, gy, gz)` (`-1f, 0f, 1f` for
 * outer-slice animation masking; `(0, 0, 0)` for the stationary inner core).
 */
internal class Cube3DMesh(
  val vertices: FloatArray,
  val indices: IntArray,
  val cubieCount: Int,
  val stickerCount: Int,
  val hasInnerCore: Boolean,
) {
  val vertexCount: Int
    get() = vertices.size / CUBE_3D_FLOATS_PER_VERTEX

  val triangleCount: Int
    get() = indices.size / 3
}

private val CORE_GRID: Vec3 = Vec3(0f, 0f, 0f)

private operator fun Vec3.plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

private operator fun Vec3.minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

private operator fun Vec3.times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)

private fun Vec3.cross(other: Vec3): Vec3 =
  Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

private fun Vec3.length(): Float = sqrt(x * x + y * y + z * z)

private data class StickerSlots(
  val s0: Float = -1f,
  val s1: Float = -1f,
  val s2: Float = -1f,
) {
  companion object {
    val None: StickerSlots = StickerSlots()

    fun single(slot: Int): StickerSlots = StickerSlots(slot.toFloat(), -1f, -1f)

    fun pair(a: Int, b: Int): StickerSlots = StickerSlots(a.toFloat(), b.toFloat(), -1f)
  }
}

private class FloatBufferList(initialCapacity: Int = 16_384) {
  private var data = FloatArray(initialCapacity)
  var size: Int = 0
    private set

  fun addVertex(
    pos: Vec3,
    normal: Vec3,
    materialId: Float,
    slots: StickerSlots = StickerSlots.None,
    cubieGrid: Vec3 = CORE_GRID,
  ): Int {
    val vertexIndex = size / CUBE_3D_FLOATS_PER_VERTEX
    ensureCapacity(size + CUBE_3D_FLOATS_PER_VERTEX)
    data[size++] = pos.x
    data[size++] = pos.y
    data[size++] = pos.z
    data[size++] = normal.x
    data[size++] = normal.y
    data[size++] = normal.z
    data[size++] = materialId
    data[size++] = slots.s0
    data[size++] = slots.s1
    data[size++] = slots.s2
    data[size++] = cubieGrid.x
    data[size++] = cubieGrid.y
    data[size++] = cubieGrid.z
    return vertexIndex
  }

  private fun ensureCapacity(required: Int) {
    if (required <= data.size) return
    var next = data.size * 2
    while (next < required) next *= 2
    data = data.copyOf(next)
  }

  fun toFloatArray(): FloatArray = data.copyOf(size)
}

private class IntBufferList(initialCapacity: Int = 16_384) {
  private var data = IntArray(initialCapacity)
  var size: Int = 0
    private set

  fun addTriangle(a: Int, b: Int, c: Int) {
    ensureCapacity(size + 3)
    data[size++] = a
    data[size++] = b
    data[size++] = c
  }

  private fun ensureCapacity(required: Int) {
    if (required <= data.size) return
    var next = data.size * 2
    while (next < required) next *= 2
    data = data.copyOf(next)
  }

  fun toIntArray(): IntArray = data.copyOf(size)
}

private fun addOrientedTriangle(
  verts: FloatBufferList,
  idxs: IntBufferList,
  p0: Vec3,
  p1: Vec3,
  p2: Vec3,
  normal: Vec3,
  materialId: Float,
  cubieGrid: Vec3,
  s0: StickerSlots = StickerSlots.None,
  s1: StickerSlots = s0,
  s2: StickerSlots = s0,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, s0, cubieGrid)
  val i1: Int
  val i2: Int
  if (geometric.dot(n) >= 0f) {
    i1 = verts.addVertex(p1, n, materialId, s1, cubieGrid)
    i2 = verts.addVertex(p2, n, materialId, s2, cubieGrid)
  } else {
    i1 = verts.addVertex(p2, n, materialId, s2, cubieGrid)
    i2 = verts.addVertex(p1, n, materialId, s1, cubieGrid)
  }
  idxs.addTriangle(i0, i1, i2)
}

private fun addOrientedQuad(
  verts: FloatBufferList,
  idxs: IntBufferList,
  p0: Vec3,
  p1: Vec3,
  p2: Vec3,
  p3: Vec3,
  normal: Vec3,
  materialId: Float,
  cubieGrid: Vec3,
  s0: StickerSlots = StickerSlots.None,
  s1: StickerSlots = s0,
  s2: StickerSlots = s0,
  s3: StickerSlots = s0,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, s0, cubieGrid)
  val i1 = verts.addVertex(p1, n, materialId, s1, cubieGrid)
  val i2 = verts.addVertex(p2, n, materialId, s2, cubieGrid)
  val i3 = verts.addVertex(p3, n, materialId, s3, cubieGrid)
  if (geometric.dot(n) >= 0f) {
    idxs.addTriangle(i0, i1, i2)
    idxs.addTriangle(i0, i2, i3)
  } else {
    idxs.addTriangle(i0, i2, i1)
    idxs.addTriangle(i0, i3, i2)
  }
}

private data class AxisFrame(val normal: Vec3, val t1: Vec3, val t2: Vec3)

private val BOX_AXIS_FRAMES: List<AxisFrame> =
  listOf(
    AxisFrame(Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f)),
    AxisFrame(Vec3(0f, 0f, -1f), Vec3(-1f, 0f, 0f), Vec3(0f, 1f, 0f)),
    AxisFrame(Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), Vec3(0f, 1f, 0f)),
    AxisFrame(Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 1f, 0f)),
    AxisFrame(Vec3(0f, 1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f)),
    AxisFrame(Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, 1f)),
  )

private val BEVEL_EDGE_PAIRS: List<Pair<Vec3, Vec3>> = buildList {
  for (i in BOX_AXIS_FRAMES.indices) {
    for (j in i + 1 until BOX_AXIS_FRAMES.size) {
      val n1 = BOX_AXIS_FRAMES[i].normal
      val n2 = BOX_AXIS_FRAMES[j].normal
      if (n1.dot(n2) == 0f) {
        add(n1 to n2)
      }
    }
  }
}

/**
 * Returns the canonical sticker slot (`0..53`) on exterior face [normal] for the cubie at grid
 * coordinates `(ix, iy, iz)` in `{-1, 0, 1}`, or `null` if that face is internal.
 */
private fun exteriorStickerSlot(ix: Int, iy: Int, iz: Int, normal: Vec3): Int? {
  val grid = Vec3(ix.toFloat(), iy.toFloat(), iz.toFloat())
  if (grid.dot(normal) < 0.5f) return null
  val basis = CUBE_FACE_BASES.first { it.normal == normal }
  val col = grid.dot(basis.u).roundToInt() + 1
  val row = grid.dot(basis.v).roundToInt() + 1
  return basis.face.startIndex + row * CUBE_3D_GRID_SIZE + col
}

private fun appendBeveledBox(
  verts: FloatBufferList,
  idxs: IntBufferList,
  center: Vec3,
  halfExtent: Float,
  bevelSize: Float,
  materialId: Float,
  cubieGrid: Vec3,
  stickerSlotForNormal: ((Vec3) -> Int?)? = null,
) {
  val h = halfExtent
  val a = halfExtent - bevelSize

  // 6 flat faces.
  for (frame in BOX_AXIS_FRAMES) {
    val n = frame.normal
    val t1 = frame.t1
    val t2 = frame.t2
    val fc = center + n * h
    val slot = stickerSlotForNormal?.invoke(n)
    val faceMaterial = if (slot != null) CUBE_3D_MATERIAL_STICKERLESS else materialId
    val faceSlots = if (slot != null) StickerSlots.single(slot) else StickerSlots.None
    addOrientedQuad(
      verts = verts,
      idxs = idxs,
      p0 = fc - t1 * a - t2 * a,
      p1 = fc + t1 * a - t2 * a,
      p2 = fc + t1 * a + t2 * a,
      p3 = fc - t1 * a + t2 * a,
      normal = n,
      materialId = faceMaterial,
      cubieGrid = cubieGrid,
      s0 = faceSlots,
    )
  }

  if (bevelSize <= 0f) return

  // 12 beveled edge strips.
  for ((n1, n2) in BEVEL_EDGE_PAIRS) {
    val edgeDir = n1.cross(n2)
    val bevelNormal = (n1 + n2).normalized()
    val slot1 = stickerSlotForNormal?.invoke(n1)
    val slot2 = stickerSlotForNormal?.invoke(n2)
    val edgeMaterial: Float
    val edgeSlots1: StickerSlots
    val edgeSlots2: StickerSlots
    when {
      slot1 != null && slot2 != null -> {
        edgeMaterial = CUBE_3D_MATERIAL_STICKERLESS
        edgeSlots1 = StickerSlots.single(slot1)
        edgeSlots2 = StickerSlots.single(slot2)
      }
      slot1 != null -> {
        edgeMaterial = CUBE_3D_MATERIAL_STICKERLESS
        edgeSlots1 = StickerSlots.single(slot1)
        edgeSlots2 = StickerSlots.single(slot1)
      }
      slot2 != null -> {
        edgeMaterial = CUBE_3D_MATERIAL_STICKERLESS
        edgeSlots1 = StickerSlots.single(slot2)
        edgeSlots2 = StickerSlots.single(slot2)
      }
      else -> {
        edgeMaterial = materialId
        edgeSlots1 = StickerSlots.None
        edgeSlots2 = StickerSlots.None
      }
    }
    addOrientedQuad(
      verts = verts,
      idxs = idxs,
      p0 = center + n1 * h + n2 * a - edgeDir * a,
      p1 = center + n2 * h + n1 * a - edgeDir * a,
      p2 = center + n2 * h + n1 * a + edgeDir * a,
      p3 = center + n1 * h + n2 * a + edgeDir * a,
      normal = bevelNormal,
      materialId = edgeMaterial,
      cubieGrid = cubieGrid,
      s0 = edgeSlots1,
      s1 = edgeSlots2,
      s2 = edgeSlots2,
      s3 = edgeSlots1,
    )
  }

  // 8 beveled corner triangles.
  for (sx in intArrayOf(-1, 1)) {
    for (sy in intArrayOf(-1, 1)) {
      for (sz in intArrayOf(-1, 1)) {
        val cornerNormal = Vec3(sx.toFloat(), sy.toFloat(), sz.toFloat()).normalized()
        val slotX = stickerSlotForNormal?.invoke(Vec3(sx.toFloat(), 0f, 0f))
        val slotY = stickerSlotForNormal?.invoke(Vec3(0f, sy.toFloat(), 0f))
        val slotZ = stickerSlotForNormal?.invoke(Vec3(0f, 0f, sz.toFloat()))
        val activeSlots = listOfNotNull(slotX, slotY, slotZ)
        val cornerMaterial =
          if (activeSlots.isNotEmpty()) CUBE_3D_MATERIAL_STICKERLESS else materialId
        val fallback =
          when (activeSlots.size) {
            1 -> StickerSlots.single(activeSlots[0])
            2 -> StickerSlots.pair(activeSlots[0], activeSlots[1])
            else -> StickerSlots.None
          }
        val c0 = if (slotX != null) StickerSlots.single(slotX) else fallback
        val c1 = if (slotY != null) StickerSlots.single(slotY) else fallback
        val c2 = if (slotZ != null) StickerSlots.single(slotZ) else fallback
        addOrientedTriangle(
          verts = verts,
          idxs = idxs,
          p0 = center + Vec3(sx * h, sy * a, sz * a),
          p1 = center + Vec3(sx * a, sy * h, sz * a),
          p2 = center + Vec3(sx * a, sy * a, sz * h),
          normal = cornerNormal,
          materialId = cornerMaterial,
          cubieGrid = cubieGrid,
          s0 = c0,
          s1 = c1,
          s2 = c2,
        )
      }
    }
  }
}

private fun buildRoundedRectLoop(
  halfExtent: Float,
  cornerRadius: Float,
  segments: Int,
): List<Pair<Float, Float>> {
  val r = cornerRadius.coerceIn(0f, halfExtent)
  val inner = halfExtent - r
  val corners =
    arrayOf(
      Triple(inner, -inner, -PI / 2.0), // (u+, v-): -90° -> 0°
      Triple(inner, inner, 0.0), // (u+, v+): 0° -> 90°
      Triple(-inner, inner, PI / 2.0), // (u-, v+): 90° -> 180°
      Triple(-inner, -inner, PI), // (u-, v-): 180° -> 270°
    )
  val points = ArrayList<Pair<Float, Float>>(corners.size * (segments + 1))
  for ((cu, cv, startAngle) in corners) {
    for (step in 0..segments) {
      val angle = startAngle + (PI / 2.0) * (step.toDouble() / segments.toDouble())
      points.add((cu + (cos(angle) * r).toFloat()) to (cv + (sin(angle) * r).toFloat()))
    }
  }
  return points
}

private fun appendRaisedRoundedSticker(
  verts: FloatBufferList,
  idxs: IntBufferList,
  faceCenter: Vec3,
  u: Vec3,
  v: Vec3,
  normal: Vec3,
  stickerIndex: Int,
  cubieGrid: Vec3,
  baseHalfExtent: Float,
  cornerRadius: Float,
  baseLift: Float,
  topHeight: Float,
  topBevelInset: Float,
) {
  val slots = StickerSlots.single(stickerIndex)
  val topHalf = (baseHalfExtent - topBevelInset).coerceAtLeast(baseHalfExtent * 0.5f)
  val topRadius = (cornerRadius - topBevelInset).coerceAtLeast(0f)

  val baseLoop = buildRoundedRectLoop(baseHalfExtent, cornerRadius, CUBE_3D_STICKER_CORNER_SEGMENTS)
  val topLoop = buildRoundedRectLoop(topHalf, topRadius, CUBE_3D_STICKER_CORNER_SEGMENTS)
  val n = normal.normalized()

  fun toWorld(lu: Float, lv: Float, lift: Float): Vec3 = faceCenter + u * lu + v * lv + n * lift

  // Top flat cap as a triangle fan from the sticker center.
  val centerVertex =
    verts.addVertex(toWorld(0f, 0f, topHeight), n, CUBE_3D_MATERIAL_STICKER, slots, cubieGrid)
  val topRingStart = verts.size / CUBE_3D_FLOATS_PER_VERTEX
  for ((tu, tv) in topLoop) {
    verts.addVertex(toWorld(tu, tv, topHeight), n, CUBE_3D_MATERIAL_STICKER, slots, cubieGrid)
  }
  val count = topLoop.size
  val checkP1 = toWorld(topLoop[0].first, topLoop[0].second, topHeight)
  val checkP2 = toWorld(topLoop[1].first, topLoop[1].second, topHeight)
  val capCenter = toWorld(0f, 0f, topHeight)
  val isCapCcw = (checkP1 - capCenter).cross(checkP2 - capCenter).dot(n) >= 0f
  for (i in 0 until count) {
    val next = (i + 1) % count
    if (isCapCcw) {
      idxs.addTriangle(centerVertex, topRingStart + i, topRingStart + next)
    } else {
      idxs.addTriangle(centerVertex, topRingStart + next, topRingStart + i)
    }
  }

  // Beveled perimeter skirt connecting raised top edge down to cubie face so edges catch specular.
  for (i in 0 until count) {
    val next = (i + 1) % count
    val b0 = toWorld(baseLoop[i].first, baseLoop[i].second, baseLift)
    val b1 = toWorld(baseLoop[next].first, baseLoop[next].second, baseLift)
    val t1 = toWorld(topLoop[next].first, topLoop[next].second, topHeight)
    val t0 = toWorld(topLoop[i].first, topLoop[i].second, topHeight)
    val edge = b1 - b0
    val slope = t0 - b0
    var skirtNormal = edge.cross(slope)
    if (skirtNormal.length() < 1e-6f) {
      skirtNormal = n
    } else {
      // Ensure the skirt normal always points outward away from the sticker center.
      val outwardRef = (b0 + b1) * 0.5f - (faceCenter + n * baseLift)
      if (skirtNormal.dot(outwardRef) < 0f) {
        skirtNormal = skirtNormal * -1f
      }
      skirtNormal = skirtNormal.normalized()
    }
    addOrientedQuad(
      verts = verts,
      idxs = idxs,
      p0 = b0,
      p1 = b1,
      p2 = t1,
      p3 = t0,
      normal = skirtNormal,
      materialId = CUBE_3D_MATERIAL_STICKER,
      cubieGrid = cubieGrid,
      s0 = slots,
    )
  }
}

private fun appendExteriorStickers(verts: FloatBufferList, idxs: IntBufferList): Int {
  val flatFaceHalf = CUBE_3D_CUBIE_HALF - CUBE_3D_BEVEL_SIZE
  val stickerHalf = flatFaceHalf * 0.88f
  val stickerCornerRadius = stickerHalf * 0.24f
  var stickerCount = 0
  for (basis in CUBE_FACE_BASES) {
    for (row in 0 until CUBE_3D_GRID_SIZE) {
      for (col in 0 until CUBE_3D_GRID_SIZE) {
        val uOffset = (col - 1) * CUBE_3D_CUBIE_PITCH
        val vOffset = (row - 1) * CUBE_3D_CUBIE_PITCH
        val faceCenter = basis.center + basis.u * uOffset + basis.v * vOffset
        val cubieGrid = basis.normal + basis.u * (col - 1).toFloat() + basis.v * (row - 1).toFloat()
        val stickerIndex = basis.face.startIndex + row * CUBE_3D_GRID_SIZE + col
        appendRaisedRoundedSticker(
          verts = verts,
          idxs = idxs,
          faceCenter = faceCenter,
          u = basis.u,
          v = basis.v,
          normal = basis.normal,
          stickerIndex = stickerIndex,
          cubieGrid = cubieGrid,
          baseHalfExtent = stickerHalf,
          cornerRadius = stickerCornerRadius,
          baseLift = CUBE_3D_STICKER_BASE_LIFT,
          topHeight = CUBE_3D_STICKER_HEIGHT,
          topBevelInset = CUBE_3D_STICKER_BEVEL_INSET,
        )
        stickerCount++
      }
    }
  }
  return stickerCount
}

private fun appendSphereCore(
  verts: FloatBufferList,
  idxs: IntBufferList,
  radius: Float,
  stacks: Int,
  sectors: Int,
  materialId: Float,
) {
  fun spherePoint(stack: Int, sector: Int): Vec3 {
    val phi = PI * stack.toDouble() / stacks.toDouble()
    val theta = 2.0 * PI * sector.toDouble() / sectors.toDouble()
    val sinPhi = sin(phi)
    return Vec3(
      x = (radius * sinPhi * cos(theta)).toFloat(),
      y = (radius * cos(phi)).toFloat(),
      z = (radius * sinPhi * sin(theta)).toFloat(),
    )
  }

  for (stack in 0 until stacks) {
    for (sector in 0 until sectors) {
      val nextSector = (sector + 1) % sectors
      val p00 = spherePoint(stack, sector)
      val p01 = spherePoint(stack, nextSector)
      val p10 = spherePoint(stack + 1, sector)
      val p11 = spherePoint(stack + 1, nextSector)
      when (stack) {
        0 -> {
          addOrientedTriangle(
            verts = verts,
            idxs = idxs,
            p0 = p00,
            p1 = p11,
            p2 = p10,
            normal = ((p00 + p11 + p10) * (1f / 3f)).normalized(),
            materialId = materialId,
            cubieGrid = CORE_GRID,
          )
        }
        stacks - 1 -> {
          addOrientedTriangle(
            verts = verts,
            idxs = idxs,
            p0 = p00,
            p1 = p01,
            p2 = p10,
            normal = ((p00 + p01 + p10) * (1f / 3f)).normalized(),
            materialId = materialId,
            cubieGrid = CORE_GRID,
          )
        }
        else -> {
          addOrientedQuad(
            verts = verts,
            idxs = idxs,
            p0 = p00,
            p1 = p01,
            p2 = p11,
            p3 = p10,
            normal = ((p00 + p01 + p11 + p10) * 0.25f).normalized(),
            materialId = materialId,
            cubieGrid = CORE_GRID,
          )
        }
      }
    }
  }
}

/**
 * Builds the procedural mesh for the requested [style]:
 * - [ScramblerCubeStyle.STICKERED]: 27 beveled dark plastic cubies, spherical inner core, and 54
 *   slightly raised rounded vinyl stickers.
 * - [ScramblerCubeStyle.STICKERLESS]: 27 beveled cubies whose exterior faces and bevels carry
 *   canonical sticker colors (blending smoothly across shared edge/corner chamfers), with dark
 *   internal seam walls and spherical inner core.
 * - [ScramblerCubeStyle.GHOST]: Outer-shell translucent frosted acrylic (no internal cubie walls or
 *   inner core) so back-face stickers read cleanly through two-pass alpha blending.
 */
internal fun buildCube3DMesh(style: ScramblerCubeStyle = ScramblerCubeStyle.STICKERED): Cube3DMesh {
  val verts = FloatBufferList(initialCapacity = 65_536)
  val idxs = IntBufferList(initialCapacity = 65_536)

  return when (style) {
    ScramblerCubeStyle.STICKERED -> {
      var cubieCount = 0
      for (ix in -1..1) {
        for (iy in -1..1) {
          for (iz in -1..1) {
            val cubieGrid = Vec3(ix.toFloat(), iy.toFloat(), iz.toFloat())
            val center =
              Vec3(
                ix * CUBE_3D_CUBIE_PITCH,
                iy * CUBE_3D_CUBIE_PITCH,
                iz * CUBE_3D_CUBIE_PITCH,
              )
            appendBeveledBox(
              verts = verts,
              idxs = idxs,
              center = center,
              halfExtent = CUBE_3D_CUBIE_HALF,
              bevelSize = CUBE_3D_BEVEL_SIZE,
              materialId = CUBE_3D_MATERIAL_PLASTIC,
              cubieGrid = cubieGrid,
            )
            cubieCount++
          }
        }
      }
      // Spherical core stays rotation-invariant inside radius 1.0 so rotating slices never clip.
      appendSphereCore(
        verts = verts,
        idxs = idxs,
        radius = CUBE_3D_CORE_RADIUS,
        stacks = CUBE_3D_CORE_STACKS,
        sectors = CUBE_3D_CORE_SECTORS,
        materialId = CUBE_3D_MATERIAL_CORE,
      )
      val stickerCount = appendExteriorStickers(verts, idxs)
      Cube3DMesh(
        vertices = verts.toFloatArray(),
        indices = idxs.toIntArray(),
        cubieCount = cubieCount,
        stickerCount = stickerCount,
        hasInnerCore = true,
      )
    }

    ScramblerCubeStyle.STICKERLESS -> {
      var cubieCount = 0
      for (ix in -1..1) {
        for (iy in -1..1) {
          for (iz in -1..1) {
            val cubieGrid = Vec3(ix.toFloat(), iy.toFloat(), iz.toFloat())
            val center =
              Vec3(
                ix * CUBE_3D_CUBIE_PITCH,
                iy * CUBE_3D_CUBIE_PITCH,
                iz * CUBE_3D_CUBIE_PITCH,
              )
            appendBeveledBox(
              verts = verts,
              idxs = idxs,
              center = center,
              halfExtent = CUBE_3D_CUBIE_HALF,
              bevelSize = CUBE_3D_BEVEL_SIZE,
              materialId = CUBE_3D_MATERIAL_PLASTIC,
              cubieGrid = cubieGrid,
              stickerSlotForNormal = { normal -> exteriorStickerSlot(ix, iy, iz, normal) },
            )
            cubieCount++
          }
        }
      }
      appendSphereCore(
        verts = verts,
        idxs = idxs,
        radius = CUBE_3D_CORE_RADIUS,
        stacks = CUBE_3D_CORE_STACKS,
        sectors = CUBE_3D_CORE_SECTORS,
        materialId = CUBE_3D_MATERIAL_CORE,
      )
      Cube3DMesh(
        vertices = verts.toFloatArray(),
        indices = idxs.toIntArray(),
        cubieCount = cubieCount,
        stickerCount = CUBE_3D_STICKER_COUNT,
        hasInnerCore = true,
      )
    }

    ScramblerCubeStyle.GHOST -> {
      // Exterior-only plastic frame faces (no hidden internal cubie side walls or inner core)
      // prevent muddy overlapping layers during two-pass alpha blending.
      val frameHalf = CUBE_3D_CUBIE_HALF - CUBE_3D_BEVEL_SIZE * 0.5f
      for (basis in CUBE_FACE_BASES) {
        for (row in 0 until CUBE_3D_GRID_SIZE) {
          for (col in 0 until CUBE_3D_GRID_SIZE) {
            val uOffset = (col - 1) * CUBE_3D_CUBIE_PITCH
            val vOffset = (row - 1) * CUBE_3D_CUBIE_PITCH
            val fc = basis.center + basis.u * uOffset + basis.v * vOffset
            val cubieGrid =
              basis.normal + basis.u * (col - 1).toFloat() + basis.v * (row - 1).toFloat()
            addOrientedQuad(
              verts = verts,
              idxs = idxs,
              p0 = fc - basis.u * frameHalf - basis.v * frameHalf,
              p1 = fc + basis.u * frameHalf - basis.v * frameHalf,
              p2 = fc + basis.u * frameHalf + basis.v * frameHalf,
              p3 = fc - basis.u * frameHalf + basis.v * frameHalf,
              normal = basis.normal,
              materialId = CUBE_3D_MATERIAL_PLASTIC,
              cubieGrid = cubieGrid,
            )
          }
        }
      }
      val stickerCount = appendExteriorStickers(verts, idxs)
      Cube3DMesh(
        vertices = verts.toFloatArray(),
        indices = idxs.toIntArray(),
        cubieCount = CUBE_3D_CUBIE_COUNT,
        stickerCount = stickerCount,
        hasInnerCore = false,
      )
    }
  }
}
