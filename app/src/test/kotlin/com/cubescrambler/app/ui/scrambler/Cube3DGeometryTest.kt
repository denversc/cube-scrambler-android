package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.cube.Face
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.roundToInt
import kotlin.math.sqrt
import org.junit.Test

class Cube3DGeometryTest {
  private val stickeredMesh = buildCube3DMesh(ScramblerCubeStyle.STICKERED)
  private val stickerlessMesh = buildCube3DMesh(ScramblerCubeStyle.STICKERLESS)
  private val ghostMesh = buildCube3DMesh(ScramblerCubeStyle.GHOST)

  private data class MeshStructureSummary(
    val nonCoreCubieCount: Int,
    val distinctStickerSlots: Set<Int>,
    val hasInnerCore: Boolean,
  )

  private fun summarizeMeshStructure(mesh: Cube3DMesh): MeshStructureSummary {
    val nonCoreCubies = mutableSetOf<Triple<Int, Int, Int>>()
    val stickerSlots = mutableSetOf<Int>()
    var hasInnerCore = false
    for (v in 0 until mesh.vertexCount) {
      val base = v * CUBE_3D_FLOATS_PER_VERTEX
      val materialId = mesh.vertices[base + 6].roundToInt()
      if (materialId == 2) {
        hasInnerCore = true
      } else {
        nonCoreCubies.add(
          Triple(
            mesh.vertices[base + 10].roundToInt(),
            mesh.vertices[base + 11].roundToInt(),
            mesh.vertices[base + 12].roundToInt(),
          ),
        )
      }
      for (slotOffset in 7..9) {
        val raw = mesh.vertices[base + slotOffset]
        if (raw >= 0f) {
          stickerSlots.add(raw.roundToInt())
        }
      }
    }
    return MeshStructureSummary(
      nonCoreCubieCount = nonCoreCubies.size,
      distinctStickerSlots = stickerSlots,
      hasInnerCore = hasInnerCore,
    )
  }

  @Test
  fun meshContainsExpectedStructureForEachStyle() {
    val expectedSlots = (0 until CUBE_3D_STICKER_COUNT).toSet()

    val stickered = summarizeMeshStructure(stickeredMesh)
    stickered.nonCoreCubieCount shouldBe 27
    stickered.distinctStickerSlots shouldBe expectedSlots
    stickered.distinctStickerSlots.size shouldBe 54
    stickered.hasInnerCore.shouldBeTrue()

    val stickerless = summarizeMeshStructure(stickerlessMesh)
    stickerless.nonCoreCubieCount shouldBe 27
    stickerless.distinctStickerSlots shouldBe expectedSlots
    stickerless.distinctStickerSlots.size shouldBe 54
    stickerless.hasInnerCore.shouldBeTrue()

    val ghost = summarizeMeshStructure(ghostMesh)
    ghost.nonCoreCubieCount shouldBe 26
    ghost.distinctStickerSlots shouldBe expectedSlots
    ghost.distinctStickerSlots.size shouldBe 54
    ghost.hasInnerCore.shouldBeFalse()
    // Ghost omits internal cubie walls and inner core, so it has far fewer triangles.
    ghostMesh.triangleCount shouldBeLessThan stickeredMesh.triangleCount

    for (mesh in listOf(stickeredMesh, stickerlessMesh, ghostMesh)) {
      mesh.vertexCount shouldBeGreaterThan 0
      mesh.triangleCount shouldBeGreaterThan 0
      (mesh.indices.size % 3) shouldBe 0
      (mesh.vertices.size % CUBE_3D_FLOATS_PER_VERTEX) shouldBe 0
    }
  }

  @Test
  fun cubieGridHasVisibleGapsAndFitsUnitCube() {
    CUBE_3D_CUBIE_GAP shouldBeGreaterThan 0f
    CUBE_3D_CUBIE_PITCH shouldBeGreaterThan (CUBE_3D_CUBIE_HALF * 2f)
    (CUBE_3D_CUBIE_PITCH + CUBE_3D_CUBIE_HALF) shouldBe (1f plusOrMinus 1e-5f)
    CUBE_3D_BEVEL_SIZE shouldBeGreaterThan 0f
    CUBE_3D_BEVEL_SIZE shouldBeLessThan CUBE_3D_CUBIE_HALF
    CUBE_3D_CORE_RADIUS shouldBeGreaterThan 0f
    CUBE_3D_CORE_RADIUS shouldBeLessThan (1f - CUBE_3D_BEVEL_SIZE)
  }

  @Test
  fun innerCoreStaysStrictlyInsideUnitSphereSoItNeverClipsRotatingSlices() {
    for (mesh in listOf(stickeredMesh, stickerlessMesh)) {
      var coreVertexCount = 0
      for (v in 0 until mesh.vertexCount) {
        val base = v * CUBE_3D_FLOATS_PER_VERTEX
        val materialId = (mesh.vertices[base + 6] + 0.5f).toInt()
        if (materialId != 2) continue
        val x = mesh.vertices[base]
        val y = mesh.vertices[base + 1]
        val z = mesh.vertices[base + 2]
        val radius = sqrt(x * x + y * y + z * z)
        radius shouldBeLessThanOrEqual (CUBE_3D_CORE_RADIUS + 1e-4f)
        radius shouldBeLessThan 1f
        coreVertexCount++
      }
      coreVertexCount shouldBeGreaterThan 0
    }
  }

  @Test
  fun allStylesStayWithinCircumscribedSphereWithValidNormalsAndStickerSlots() {
    val maxRadius = sqrt(3f)
    val styleExpectedMaterials =
      listOf(
        stickeredMesh to setOf(0, 1, 2),
        stickerlessMesh to setOf(0, 2, 3),
        ghostMesh to setOf(0, 1),
      )

    for ((mesh, expectedMaterials) in styleExpectedMaterials) {
      val seenMaterials = mutableSetOf<Int>()
      val seenStickerSlots = mutableSetOf<Int>()

      for (v in 0 until mesh.vertexCount) {
        val base = v * CUBE_3D_FLOATS_PER_VERTEX
        val x = mesh.vertices[base]
        val y = mesh.vertices[base + 1]
        val z = mesh.vertices[base + 2]
        val nx = mesh.vertices[base + 3]
        val ny = mesh.vertices[base + 4]
        val nz = mesh.vertices[base + 5]
        val materialId = (mesh.vertices[base + 6] + 0.5f).toInt()

        x.isFinite().shouldBeTrue()
        y.isFinite().shouldBeTrue()
        z.isFinite().shouldBeTrue()
        val radius = sqrt(x * x + y * y + z * z)
        radius shouldBeLessThanOrEqual maxRadius

        val normalLen = sqrt(nx * nx + ny * ny + nz * nz)
        normalLen shouldBe (1f plusOrMinus 1e-3f)

        seenMaterials.add(materialId)
        for (slotOffset in 7..9) {
          val raw = mesh.vertices[base + slotOffset]
          val slot = if (raw >= 0f) (raw + 0.5f).toInt() else -1
          if (materialId == 1 || materialId == 3) {
            if (slotOffset == 7) {
              (slot in 0 until CUBE_3D_STICKER_COUNT).shouldBeTrue()
              seenStickerSlots.add(slot)
            } else {
              (slot == -1 || slot in 0 until CUBE_3D_STICKER_COUNT).shouldBeTrue()
              if (slot >= 0) seenStickerSlots.add(slot)
            }
          } else {
            slot shouldBe -1
          }
        }

        val gx = mesh.vertices[base + 10]
        val gy = mesh.vertices[base + 11]
        val gz = mesh.vertices[base + 12]
        (gx in setOf(-1f, 0f, 1f)).shouldBeTrue()
        (gy in setOf(-1f, 0f, 1f)).shouldBeTrue()
        (gz in setOf(-1f, 0f, 1f)).shouldBeTrue()
        if (materialId == 2) {
          gx shouldBe 0f
          gy shouldBe 0f
          gz shouldBe 0f
        }
      }

      seenMaterials shouldBe expectedMaterials
      seenStickerSlots shouldBe (0 until CUBE_3D_STICKER_COUNT).toSet()
    }
  }

  @Test
  fun allTrianglesHaveValidIndicesAndOutwardWindingAcrossAllStyles() {
    for (mesh in listOf(stickeredMesh, stickerlessMesh, ghostMesh)) {
      for (t in 0 until mesh.triangleCount) {
        val i0 = mesh.indices[t * 3]
        val i1 = mesh.indices[t * 3 + 1]
        val i2 = mesh.indices[t * 3 + 2]

        (i0 in 0 until mesh.vertexCount).shouldBeTrue()
        (i1 in 0 until mesh.vertexCount).shouldBeTrue()
        (i2 in 0 until mesh.vertexCount).shouldBeTrue()

        val b0 = i0 * CUBE_3D_FLOATS_PER_VERTEX
        val b1 = i1 * CUBE_3D_FLOATS_PER_VERTEX
        val b2 = i2 * CUBE_3D_FLOATS_PER_VERTEX

        val e1x = mesh.vertices[b1] - mesh.vertices[b0]
        val e1y = mesh.vertices[b1 + 1] - mesh.vertices[b0 + 1]
        val e1z = mesh.vertices[b1 + 2] - mesh.vertices[b0 + 2]
        val e2x = mesh.vertices[b2] - mesh.vertices[b0]
        val e2y = mesh.vertices[b2 + 1] - mesh.vertices[b0 + 1]
        val e2z = mesh.vertices[b2 + 2] - mesh.vertices[b0 + 2]

        val cx = e1y * e2z - e1z * e2y
        val cy = e1z * e2x - e1x * e2z
        val cz = e1x * e2y - e1y * e2x
        val area2 = sqrt(cx * cx + cy * cy + cz * cz)
        area2 shouldBeGreaterThan 1e-8f

        val dot =
          cx * mesh.vertices[b0 + 3] + cy * mesh.vertices[b0 + 4] + cz * mesh.vertices[b0 + 5]
        dot shouldBeGreaterThan 0f
      }
    }
  }

  @Test
  fun stickerCentersMatchCanonicalFaceOrdering() {
    for (basis in CUBE_FACE_BASES) {
      val centerSlot = basis.face.startIndex + 4 // row = 1, col = 1
      val expectedX = basis.normal.x * (1f + CUBE_3D_STICKER_HEIGHT)
      val expectedY = basis.normal.y * (1f + CUBE_3D_STICKER_HEIGHT)
      val expectedZ = basis.normal.z * (1f + CUBE_3D_STICKER_HEIGHT)

      var foundTopCapCenter = false
      for (v in 0 until stickeredMesh.vertexCount) {
        val base = v * CUBE_3D_FLOATS_PER_VERTEX
        val slot =
          if (stickeredMesh.vertices[base + 7] >= 0f)
            (stickeredMesh.vertices[base + 7] + 0.5f).toInt()
          else -1
        if (slot != centerSlot) continue
        val dx = stickeredMesh.vertices[base] - expectedX
        val dy = stickeredMesh.vertices[base + 1] - expectedY
        val dz = stickeredMesh.vertices[base + 2] - expectedZ
        if (sqrt(dx * dx + dy * dy + dz * dz) < 1e-4f) {
          foundTopCapCenter = true
          break
        }
      }
      foundTopCapCenter.shouldBeTrue()
    }

    // Verify top-left sticker (index 0) on FRONT sits left and above bottom-right (index 8).
    val frontTopLeft = averageStickerPos(stickeredMesh, Face.FRONT.startIndex)
    val frontBottomRight = averageStickerPos(stickeredMesh, Face.FRONT.startIndex + 8)
    frontTopLeft.x shouldBeLessThan frontBottomRight.x
    frontTopLeft.y shouldBeGreaterThan frontBottomRight.y

    val slTopLeft = averageStickerPos(stickerlessMesh, Face.FRONT.startIndex)
    val slBottomRight = averageStickerPos(stickerlessMesh, Face.FRONT.startIndex + 8)
    slTopLeft.x shouldBeLessThan slBottomRight.x
    slTopLeft.y shouldBeGreaterThan slBottomRight.y
  }

  @Test
  fun proceduralSeamAoDarkensInternalWallsWhileKeepingExposedCentersBright() {
    for (mesh in listOf(stickeredMesh, stickerlessMesh, ghostMesh)) {
      for (v in 0 until mesh.vertexCount) {
        val ao = mesh.vertices[v * CUBE_3D_FLOATS_PER_VERTEX + 13]
        ao.isFinite().shouldBeTrue()
        (ao in 0f..1f).shouldBeTrue()
      }
    }

    for (mesh in listOf(stickeredMesh, stickerlessMesh)) {
      var minInternalAo = 1f
      var internalAoSum = 0f
      var internalCount = 0
      var exteriorAoSum = 0f
      var exteriorCount = 0
      var maxAo = 0f

      for (v in 0 until mesh.vertexCount) {
        val base = v * CUBE_3D_FLOATS_PER_VERTEX
        val nx = mesh.vertices[base + 3]
        val ny = mesh.vertices[base + 4]
        val nz = mesh.vertices[base + 5]
        val materialId = (mesh.vertices[base + 6] + 0.5f).toInt()
        val gx = mesh.vertices[base + 10]
        val gy = mesh.vertices[base + 11]
        val gz = mesh.vertices[base + 12]
        val ao = mesh.vertices[base + 13]
        if (ao > maxAo) maxAo = ao

        if (materialId == 2) {
          // Inner core uses its own matte material shading and stays unoccluded (ao == 1f).
          ao shouldBe 1f
          continue
        }

        val dotGridNormal = gx * nx + gy * ny + gz * nz
        val isAxisAligned =
          (kotlin.math.abs(nx) > 0.99f &&
            kotlin.math.abs(ny) < 0.01f &&
            kotlin.math.abs(nz) < 0.01f) ||
            (kotlin.math.abs(ny) > 0.99f &&
              kotlin.math.abs(nx) < 0.01f &&
              kotlin.math.abs(nz) < 0.01f) ||
            (kotlin.math.abs(nz) > 0.99f &&
              kotlin.math.abs(nx) < 0.01f &&
              kotlin.math.abs(ny) < 0.01f)
        if (!isAxisAligned) continue

        if (dotGridNormal < 0.5f && materialId == 0) {
          if (ao < minInternalAo) minInternalAo = ao
          internalAoSum += ao
          internalCount++
        } else if (dotGridNormal >= 0.5f) {
          exteriorAoSum += ao
          exteriorCount++
        }
      }

      internalCount shouldBeGreaterThan 0
      exteriorCount shouldBeGreaterThan 0
      maxAo shouldBe (1f plusOrMinus 1e-4f)
      minInternalAo shouldBeLessThan 0.5f
      (internalAoSum / internalCount) shouldBeLessThan (exteriorAoSum / exteriorCount)
    }
  }

  private fun averageStickerPos(mesh: Cube3DMesh, slot: Int): Vec3 {
    var sx = 0f
    var sy = 0f
    var sz = 0f
    var count = 0
    for (v in 0 until mesh.vertexCount) {
      val base = v * CUBE_3D_FLOATS_PER_VERTEX
      val s = if (mesh.vertices[base + 7] >= 0f) (mesh.vertices[base + 7] + 0.5f).toInt() else -1
      if (s == slot) {
        sx += mesh.vertices[base]
        sy += mesh.vertices[base + 1]
        sz += mesh.vertices[base + 2]
        count++
      }
    }
    return Vec3(sx / count, sy / count, sz / count)
  }
}
