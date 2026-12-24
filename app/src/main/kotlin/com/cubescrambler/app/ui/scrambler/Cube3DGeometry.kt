package com.cubescrambler.app.ui.scrambler

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal const val CUBE_3D_GRID_SIZE: Int = 3
internal const val CUBE_3D_CUBIE_COUNT: Int = 27
internal const val CUBE_3D_STICKER_COUNT: Int = 54
internal const val CUBE_3D_FLOATS_PER_VERTEX: Int = 8

internal const val CUBE_3D_CUBIE_GAP: Float = 0.016f
internal const val CUBE_3D_CUBIE_SIZE: Float =
  (2f - CUBE_3D_CUBIE_GAP * (CUBE_3D_GRID_SIZE - 1)) / CUBE_3D_GRID_SIZE
internal const val CUBE_3D_CUBIE_HALF: Float = CUBE_3D_CUBIE_SIZE / 2f
internal const val CUBE_3D_CUBIE_PITCH: Float = CUBE_3D_CUBIE_SIZE + CUBE_3D_CUBIE_GAP
internal const val CUBE_3D_BEVEL_SIZE: Float = CUBE_3D_CUBIE_HALF * 0.10f
internal const val CUBE_3D_CORE_HALF: Float = 0.88f

internal const val CUBE_3D_STICKER_HEIGHT: Float = 0.014f
internal const val CUBE_3D_STICKER_BASE_LIFT: Float = 0.001f
internal const val CUBE_3D_STICKER_BEVEL_INSET: Float = 0.009f
internal const val CUBE_3D_STICKER_CORNER_SEGMENTS: Int = 5

/**
 * Pure Kotlin indexed triangle mesh for the 3D Rubik's cube.
 *
 * Each vertex packs 8 floats: `position (x, y, z)`, `normal (nx, ny, nz)`, `materialId` (`0f` =
 * satin plastic cubie, `1f` = slightly glossy sticker, `2f` = deep matte inner core), and
 * `stickerIndex` (`0..53` for stickers, `-1f` otherwise).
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

private const val MATERIAL_PLASTIC: Float = 0f
private const val MATERIAL_STICKER: Float = 1f
private const val MATERIAL_CORE: Float = 2f

private operator fun Vec3.plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

private operator fun Vec3.minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

private operator fun Vec3.times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)

private fun Vec3.cross(other: Vec3): Vec3 =
  Vec3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)

private fun Vec3.length(): Float = sqrt(x * x + y * y + z * z)

private class FloatBufferList(initialCapacity: Int = 16_384) {
  private var data = FloatArray(initialCapacity)
  var size: Int = 0
    private set

  fun addVertex(pos: Vec3, normal: Vec3, materialId: Float, stickerIndex: Float): Int {
    val vertexIndex = size / CUBE_3D_FLOATS_PER_VERTEX
    ensureCapacity(size + CUBE_3D_FLOATS_PER_VERTEX)
    data[size++] = pos.x
    data[size++] = pos.y
    data[size++] = pos.z
    data[size++] = normal.x
    data[size++] = normal.y
    data[size++] = normal.z
    data[size++] = materialId
    data[size++] = stickerIndex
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
  stickerIndex: Float,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, stickerIndex)
  val i1: Int
  val i2: Int
  if (geometric.dot(n) >= 0f) {
    i1 = verts.addVertex(p1, n, materialId, stickerIndex)
    i2 = verts.addVertex(p2, n, materialId, stickerIndex)
  } else {
    i1 = verts.addVertex(p2, n, materialId, stickerIndex)
    i2 = verts.addVertex(p1, n, materialId, stickerIndex)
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
  stickerIndex: Float,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, stickerIndex)
  val i1 = verts.addVertex(p1, n, materialId, stickerIndex)
  val i2 = verts.addVertex(p2, n, materialId, stickerIndex)
  val i3 = verts.addVertex(p3, n, materialId, stickerIndex)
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

private fun appendBeveledBox(
  verts: FloatBufferList,
  idxs: IntBufferList,
  center: Vec3,
  halfExtent: Float,
  bevelSize: Float,
  materialId: Float,
) {
  val h = halfExtent
  val a = halfExtent - bevelSize

  // 6 flat faces.
  for (frame in BOX_AXIS_FRAMES) {
    val n = frame.normal
    val t1 = frame.t1
    val t2 = frame.t2
    val fc = center + n * h
    addOrientedQuad(
      verts = verts,
      idxs = idxs,
      p0 = fc - t1 * a - t2 * a,
      p1 = fc + t1 * a - t2 * a,
      p2 = fc + t1 * a + t2 * a,
      p3 = fc - t1 * a + t2 * a,
      normal = n,
      materialId = materialId,
      stickerIndex = -1f,
    )
  }

  if (bevelSize <= 0f) return

  // 12 beveled edge strips.
  for ((n1, n2) in BEVEL_EDGE_PAIRS) {
    val edgeDir = n1.cross(n2)
    val bevelNormal = (n1 + n2).normalized()
    addOrientedQuad(
      verts = verts,
      idxs = idxs,
      p0 = center + n1 * h + n2 * a - edgeDir * a,
      p1 = center + n2 * h + n1 * a - edgeDir * a,
      p2 = center + n2 * h + n1 * a + edgeDir * a,
      p3 = center + n1 * h + n2 * a + edgeDir * a,
      normal = bevelNormal,
      materialId = materialId,
      stickerIndex = -1f,
    )
  }

  // 8 beveled corner triangles.
  for (sx in intArrayOf(-1, 1)) {
    for (sy in intArrayOf(-1, 1)) {
      for (sz in intArrayOf(-1, 1)) {
        val cornerNormal = Vec3(sx.toFloat(), sy.toFloat(), sz.toFloat()).normalized()
        addOrientedTriangle(
          verts = verts,
          idxs = idxs,
          p0 = center + Vec3(sx * h, sy * a, sz * a),
          p1 = center + Vec3(sx * a, sy * h, sz * a),
          p2 = center + Vec3(sx * a, sy * a, sz * h),
          normal = cornerNormal,
          materialId = materialId,
          stickerIndex = -1f,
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
  baseHalfExtent: Float,
  cornerRadius: Float,
  baseLift: Float,
  topHeight: Float,
  topBevelInset: Float,
) {
  val slot = stickerIndex.toFloat()
  val topHalf = (baseHalfExtent - topBevelInset).coerceAtLeast(baseHalfExtent * 0.5f)
  val topRadius = (cornerRadius - topBevelInset).coerceAtLeast(0f)

  val baseLoop = buildRoundedRectLoop(baseHalfExtent, cornerRadius, CUBE_3D_STICKER_CORNER_SEGMENTS)
  val topLoop = buildRoundedRectLoop(topHalf, topRadius, CUBE_3D_STICKER_CORNER_SEGMENTS)
  val n = normal.normalized()

  fun toWorld(lu: Float, lv: Float, lift: Float): Vec3 = faceCenter + u * lu + v * lv + n * lift

  // Top flat cap as a triangle fan from the sticker center.
  val centerVertex = verts.addVertex(toWorld(0f, 0f, topHeight), n, MATERIAL_STICKER, slot)
  val topRingStart = verts.size / CUBE_3D_FLOATS_PER_VERTEX
  for ((tu, tv) in topLoop) {
    verts.addVertex(toWorld(tu, tv, topHeight), n, MATERIAL_STICKER, slot)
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
      materialId = MATERIAL_STICKER,
      stickerIndex = slot,
    )
  }
}

/**
 * Builds the complete procedural mesh for the 3D Rubik's cube:
 * - 27 individual beveled dark plastic cubies arranged in a 3x3x3 grid with visible gaps
 * - 1 solid dark inner core recessed inside the gaps so the background never shows through
 * - 54 slightly raised rounded stickers matching `CUBE_FACE_BASES` and `Transform.kt` ordering
 */
internal fun buildCube3DMesh(): Cube3DMesh {
  val verts = FloatBufferList(initialCapacity = 65_536)
  val idxs = IntBufferList(initialCapacity = 65_536)

  // 27 beveled cubies.
  var cubieCount = 0
  for (ix in -1..1) {
    for (iy in -1..1) {
      for (iz in -1..1) {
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
          materialId = MATERIAL_PLASTIC,
        )
        cubieCount++
      }
    }
  }

  // Solid dark inner core recessed inside the gaps between outer cubies.
  appendBeveledBox(
    verts = verts,
    idxs = idxs,
    center = Vec3(0f, 0f, 0f),
    halfExtent = CUBE_3D_CORE_HALF,
    bevelSize = 0f,
    materialId = MATERIAL_CORE,
  )

  // 54 slightly raised rounded stickers aligned to canonical Face.startIndex + row * 3 + col.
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
        val stickerIndex = basis.face.startIndex + row * CUBE_3D_GRID_SIZE + col
        appendRaisedRoundedSticker(
          verts = verts,
          idxs = idxs,
          faceCenter = faceCenter,
          u = basis.u,
          v = basis.v,
          normal = basis.normal,
          stickerIndex = stickerIndex,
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

  return Cube3DMesh(
    vertices = verts.toFloatArray(),
    indices = idxs.toIntArray(),
    cubieCount = cubieCount,
    stickerCount = stickerCount,
    hasInnerCore = true,
  )
}
