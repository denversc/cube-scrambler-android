package com.cubescrambler.app.ui.scrambler

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val CUBE_3D_FLOATS_PER_VERTEX: Int = 14

/**
 * Pure Kotlin indexed triangle mesh for the 3D Rubik's cube.
 *
 * Each vertex packs 14 floats: `position (x, y, z)`, `normal (nx, ny, nz)`, `materialId` (`0f` =
 * satin dark plastic, `1f` = vinyl/frosted sticker, `2f` = deep matte inner core, `3f` = satin
 * molded ABS stickerless body/bevel), up to three `stickerSlots (s0, s1, s2)` (`0..53` for active
 * sticker color lookup, `-1f` when unused), `cubieGrid (gx, gy, gz)` (`-1f, 0f, 1f` for outer-slice
 * animation masking; `(0, 0, 0)` for the stationary inner core), and procedural seam `ao` in `[0f,
 * 1f]` (`1f` = fully exposed).
 */
internal class Cube3DMesh(
  val vertices: FloatArray,
  val indices: IntArray,
) {
  val vertexCount: Int
    get() = vertices.size / CUBE_3D_FLOATS_PER_VERTEX

  val triangleCount: Int
    get() = indices.size / 3
}

private val CORE_GRID: Vec3 = Vec3(0f, 0f, 0f)

internal data class StickerSlots(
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

internal class FloatBufferList(initialCapacity: Int = 16_384) {
  private var data = FloatArray(initialCapacity)
  var size: Int = 0
    private set

  fun addVertex(
    pos: Vec3,
    normal: Vec3,
    materialId: Float,
    slots: StickerSlots = StickerSlots.None,
    cubieGrid: Vec3 = CORE_GRID,
    ao: Float = 1f,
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
    data[size++] = ao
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

internal class IntBufferList(initialCapacity: Int = 16_384) {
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

internal fun addOrientedTriangle(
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
  ao0: Float = 1f,
  ao1: Float = ao0,
  ao2: Float = ao0,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, s0, cubieGrid, ao0)
  val i1: Int
  val i2: Int
  if (geometric.dot(n) >= 0f) {
    i1 = verts.addVertex(p1, n, materialId, s1, cubieGrid, ao1)
    i2 = verts.addVertex(p2, n, materialId, s2, cubieGrid, ao2)
  } else {
    i1 = verts.addVertex(p2, n, materialId, s2, cubieGrid, ao2)
    i2 = verts.addVertex(p1, n, materialId, s1, cubieGrid, ao1)
  }
  idxs.addTriangle(i0, i1, i2)
}

internal fun addOrientedQuad(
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
  ao0: Float = 1f,
  ao1: Float = ao0,
  ao2: Float = ao0,
  ao3: Float = ao0,
) {
  val n = normal.normalized()
  val geometric = (p1 - p0).cross(p2 - p0)
  val i0 = verts.addVertex(p0, n, materialId, s0, cubieGrid, ao0)
  val i1 = verts.addVertex(p1, n, materialId, s1, cubieGrid, ao1)
  val i2 = verts.addVertex(p2, n, materialId, s2, cubieGrid, ao2)
  val i3 = verts.addVertex(p3, n, materialId, s3, cubieGrid, ao3)
  if (geometric.dot(n) >= 0f) {
    idxs.addTriangle(i0, i1, i2)
    idxs.addTriangle(i0, i2, i3)
  } else {
    idxs.addTriangle(i0, i2, i1)
    idxs.addTriangle(i0, i3, i2)
  }
}

internal fun buildRoundedRectLoop(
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

internal fun appendSphereCore(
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
