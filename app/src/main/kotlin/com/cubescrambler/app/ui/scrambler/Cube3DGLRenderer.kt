package com.cubescrambler.app.ui.scrambler

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10

private const val BYTES_PER_FLOAT = 4
private const val BYTES_PER_INT = 4
private const val NEAR_PLANE = 0.5f
private const val FAR_PLANE = 10.0f

private const val VERTEX_SHADER_SOURCE =
  """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in float aMaterialId;
layout(location = 3) in vec3 aStickerSlots;
layout(location = 4) in vec3 aCubieGrid;
layout(location = 5) in float aAo;

uniform mat4 uMvpMatrix;
uniform mat4 uModelViewMatrix;
uniform mat3 uNormalMatrix;
uniform mat4 uSliceRotationMatrix;
uniform vec3 uSliceMaskAxis;
uniform vec3 uStickerColors[54];

out vec3 vViewPos;
out vec3 vViewNormal;
flat out int vMaterialId;
out vec3 vStickerColorLinear;
out float vAo;

vec3 srgbToLinear(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(2.2));
}

vec3 lookupSlotLinear(float rawSlot) {
  int idx = int(clamp(rawSlot + 0.5, 0.0, 53.0));
  return srgbToLinear(uStickerColors[idx]);
}

void main() {
  bool inSlice = dot(uSliceMaskAxis, aCubieGrid) > 0.5;
  vec4 localPos = inSlice ? (uSliceRotationMatrix * vec4(aPosition, 1.0)) : vec4(aPosition, 1.0);
  vec3 localNormal = inSlice ? (mat3(uSliceRotationMatrix) * aNormal) : aNormal;

  vec4 viewPos = uModelViewMatrix * localPos;
  vViewPos = viewPos.xyz;
  vViewNormal = normalize(uNormalMatrix * localNormal);
  vMaterialId = int(aMaterialId + 0.5);
  vAo = clamp(aAo, 0.0, 1.0);

  vec3 accum = vec3(0.0);
  float count = 0.0;
  if (aStickerSlots.x >= 0.0) {
    accum += lookupSlotLinear(aStickerSlots.x);
    count += 1.0;
  }
  if (aStickerSlots.y >= 0.0) {
    accum += lookupSlotLinear(aStickerSlots.y);
    count += 1.0;
  }
  if (aStickerSlots.z >= 0.0) {
    accum += lookupSlotLinear(aStickerSlots.z);
    count += 1.0;
  }
  vStickerColorLinear = count > 0.0 ? (accum / count) : vec3(0.0);

  gl_Position = uMvpMatrix * localPos;
}
"""

private const val FRAGMENT_SHADER_SOURCE =
  """#version 300 es
precision highp float;

in vec3 vViewPos;
in vec3 vViewNormal;
flat in int vMaterialId;
in vec3 vStickerColorLinear;
in float vAo;

uniform vec3 uKeyLightDir;
uniform vec3 uPlasticColor;
uniform vec3 uCoreColor;
uniform float uIsDarkTheme;
uniform int uStyleMode;

out vec4 fragColor;

vec3 srgbToLinear(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(2.2));
}

vec3 linearToSrgb(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

void main() {
  vec3 N = normalize(vViewNormal) * (gl_FrontFacing ? 1.0 : -1.0);
  vec3 V = normalize(-vViewPos);
  vec3 L = normalize(uKeyLightDir);
  vec3 H = normalize(L + V);

  vec3 fillDir = normalize(vec3(-0.55, -0.25, 0.78));
  vec3 rimDir = normalize(vec3(-0.30, 0.65, -0.68));
  float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);

  vec3 albedo;
  float ambientStrength;
  float diffuseStrength;
  float fillStrength;
  float specStrength;
  float shininess;
  float rimStrength;
  float alpha = 1.0;

  bool isGhost = (uStyleMode == 2);
  // Keep translucent frosted acrylic bright and clean without seam darkening.
  float ao = isGhost ? 1.0 : vAo;
  float directAo = mix(0.45, 1.0, ao);

  if (vMaterialId == 1) {
    albedo = vStickerColorLinear;
    if (isGhost) {
      // Frosted acrylic sticker: keep near-white stickers legible on light card backgrounds.
      float luma = dot(albedo, vec3(0.2126, 0.7152, 0.0722));
      float whiteMask = smoothstep(0.62, 0.90, luma) * (1.0 - uIsDarkTheme);
      albedo = mix(albedo, srgbToLinear(vec3(0.62, 0.69, 0.78)), whiteMask * 0.75);
      ambientStrength = gl_FrontFacing ? 0.56 : 0.66;
      diffuseStrength = gl_FrontFacing ? 0.48 : 0.34;
      fillStrength = 0.16;
      specStrength = 0.34;
      shininess = 44.0;
      rimStrength = 0.18;
      float baseAlpha = gl_FrontFacing ? 0.42 : 0.36;
      alpha = mix(baseAlpha, 0.66, fresnel) + whiteMask * 0.08;
    } else {
      // Slightly glossy vinyl stickers: vivid, crisp Blinn-Phong highlight.
      ambientStrength = 0.52;
      diffuseStrength = 0.56;
      fillStrength = 0.14;
      specStrength = 0.28;
      shininess = 56.0;
      rimStrength = 0.05;
    }
  } else if (vMaterialId == 3) {
    // Satin molded ABS stickerless cubie face & bevel: softer specular, crisp chamfer glints.
    albedo = vStickerColorLinear;
    ambientStrength = 0.50;
    diffuseStrength = 0.58;
    fillStrength = 0.16;
    specStrength = 0.20;
    shininess = 30.0;
    rimStrength = 0.08;
  } else if (vMaterialId == 2) {
    // Deep matte inner core so seams stay convincingly dark.
    albedo = srgbToLinear(uCoreColor);
    ambientStrength = 0.28;
    diffuseStrength = 0.18;
    fillStrength = 0.04;
    specStrength = 0.0;
    shininess = 8.0;
    rimStrength = 0.0;
  } else {
    if (isGhost) {
      // Subtle translucent frosted acrylic frame outlining each cubie cell.
      vec3 ghostEdgeSrgb = mix(vec3(0.28, 0.34, 0.43), vec3(0.62, 0.70, 0.82), uIsDarkTheme);
      albedo = srgbToLinear(ghostEdgeSrgb);
      ambientStrength = 0.62;
      diffuseStrength = 0.36;
      fillStrength = 0.16;
      specStrength = 0.26;
      shininess = 28.0;
      rimStrength = 0.22;
      float frameBase = gl_FrontFacing ? 0.16 : 0.10;
      alpha = mix(frameBase, 0.38, fresnel);
    } else {
      // Satin dark plastic cubies & bevels: softer broader specular glints on chamfers.
      albedo = srgbToLinear(uPlasticColor);
      ambientStrength = mix(0.42, 0.58, uIsDarkTheme);
      diffuseStrength = mix(0.55, 0.70, uIsDarkTheme);
      fillStrength = mix(0.20, 0.30, uIsDarkTheme);
      specStrength = mix(0.24, 0.34, uIsDarkTheme);
      shininess = 26.0;
      rimStrength = mix(0.10, 0.18, uIsDarkTheme);
    }
  }

  float hemi = 0.5 + 0.5 * N.y;
  vec3 ambient = albedo * ambientStrength * mix(0.88, 1.08, hemi) * ao;

  float ndotl = max(dot(N, L), 0.0);
  float fill = max(dot(N, fillDir), 0.0);
  vec3 diffuse = albedo * (ndotl * diffuseStrength * directAo + fill * fillStrength * ao);

  float spec = (ndotl > 0.0 && specStrength > 0.0) ? pow(max(dot(N, H), 0.0), shininess) : 0.0;
  vec3 specular = vec3(spec * specStrength * directAo);

  float rim = fresnel * max(dot(N, rimDir) * 0.5 + 0.5, 0.0) * rimStrength * ao;
  vec3 rimLight = vec3(rim);

  vec3 colorLinear = ambient + diffuse + specular + rimLight;
  fragColor = vec4(clamp(linearToSrgb(colorLinear), 0.0, 1.0), clamp(alpha, 0.0, 1.0));
}
"""

internal data class Cube3DRenderState(
  val yawDegrees: Float = 0f,
  val pitchDegrees: Float = 0f,
  val zoomFactor: Float = 1f,
  val cubeStyle: ScramblerCubeStyle = ScramblerCubeStyle.STICKERED,
  val sliceMaskAxis: Vec3 = Vec3(0f, 0f, 0f),
  val sliceAxis: Vec3 = Vec3(1f, 0f, 0f),
  val sliceAngleDegrees: Float = 0f,
  val backgroundColor: Color = Color.White,
  val plasticColor: Color = Color(0xFF1F2328),
  val coreColor: Color = Color(0xFF0A0C10),
  val isDarkTheme: Boolean = false,
  val stickerRgb: FloatArray = FloatArray(CUBE_3D_STICKER_COUNT * 3),
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is Cube3DRenderState) return false
    return yawDegrees == other.yawDegrees &&
      pitchDegrees == other.pitchDegrees &&
      zoomFactor == other.zoomFactor &&
      cubeStyle == other.cubeStyle &&
      sliceMaskAxis == other.sliceMaskAxis &&
      sliceAxis == other.sliceAxis &&
      sliceAngleDegrees == other.sliceAngleDegrees &&
      backgroundColor == other.backgroundColor &&
      plasticColor == other.plasticColor &&
      coreColor == other.coreColor &&
      isDarkTheme == other.isDarkTheme &&
      stickerRgb.contentEquals(other.stickerRgb)
  }

  override fun hashCode(): Int {
    var result = yawDegrees.hashCode()
    result = 31 * result + pitchDegrees.hashCode()
    result = 31 * result + zoomFactor.hashCode()
    result = 31 * result + cubeStyle.hashCode()
    result = 31 * result + sliceMaskAxis.hashCode()
    result = 31 * result + sliceAxis.hashCode()
    result = 31 * result + sliceAngleDegrees.hashCode()
    result = 31 * result + backgroundColor.hashCode()
    result = 31 * result + plasticColor.hashCode()
    result = 31 * result + coreColor.hashCode()
    result = 31 * result + isDarkTheme.hashCode()
    result = 31 * result + stickerRgb.contentHashCode()
    return result
  }
}

internal fun CubeState.toStickerRgbArray(): FloatArray {
  val out = FloatArray(CUBE_3D_STICKER_COUNT * 3)
  for (face in Face.entries) {
    val stickers = face(face)
    for (i in stickers.indices) {
      val color = stickers[i].toStickerColor()
      val base = (face.startIndex + i) * 3
      out[base] = color.red
      out[base + 1] = color.green
      out[base + 2] = color.blue
    }
  }
  return out
}

/**
 * EGL config chooser that prefers 4x MSAA with a 24-bit depth buffer and gracefully falls back to
 * non-MSAA or 16-bit depth if unsupported.
 */
internal class Cube3DEglConfigChooser : GLSurfaceView.EGLConfigChooser {
  override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
    val candidates =
      listOf(
        intArrayOf(
          EGL10.EGL_RENDERABLE_TYPE,
          EGL_OPENGL_ES3_BIT,
          EGL10.EGL_SURFACE_TYPE,
          EGL10.EGL_WINDOW_BIT,
          EGL10.EGL_RED_SIZE,
          8,
          EGL10.EGL_GREEN_SIZE,
          8,
          EGL10.EGL_BLUE_SIZE,
          8,
          EGL10.EGL_ALPHA_SIZE,
          8,
          EGL10.EGL_DEPTH_SIZE,
          24,
          EGL10.EGL_SAMPLE_BUFFERS,
          1,
          EGL10.EGL_SAMPLES,
          4,
          EGL10.EGL_NONE,
        ),
        intArrayOf(
          EGL10.EGL_RENDERABLE_TYPE,
          EGL_OPENGL_ES3_BIT,
          EGL10.EGL_SURFACE_TYPE,
          EGL10.EGL_WINDOW_BIT,
          EGL10.EGL_RED_SIZE,
          8,
          EGL10.EGL_GREEN_SIZE,
          8,
          EGL10.EGL_BLUE_SIZE,
          8,
          EGL10.EGL_ALPHA_SIZE,
          8,
          EGL10.EGL_DEPTH_SIZE,
          24,
          EGL10.EGL_NONE,
        ),
        intArrayOf(
          EGL10.EGL_RENDERABLE_TYPE,
          EGL_OPENGL_ES3_BIT,
          EGL10.EGL_SURFACE_TYPE,
          EGL10.EGL_WINDOW_BIT,
          EGL10.EGL_RED_SIZE,
          8,
          EGL10.EGL_GREEN_SIZE,
          8,
          EGL10.EGL_BLUE_SIZE,
          8,
          EGL10.EGL_DEPTH_SIZE,
          16,
          EGL10.EGL_NONE,
        ),
      )

    val numConfig = IntArray(1)
    for (spec in candidates) {
      if (egl.eglChooseConfig(display, spec, null, 0, numConfig) && numConfig[0] > 0) {
        val configs = arrayOfNulls<EGLConfig>(numConfig[0])
        if (egl.eglChooseConfig(display, spec, configs, numConfig[0], numConfig)) {
          val chosen = configs.firstOrNull { it != null }
          if (chosen != null) return chosen
        }
      }
    }
    throw IllegalStateException("No compatible OpenGL ES 3.0 EGLConfig found")
  }

  private companion object {
    const val EGL_OPENGL_ES3_BIT = 0x0040
  }
}

private data class MeshBuffers(
  val vaoId: Int,
  val vboId: Int,
  val iboId: Int,
  val indexCount: Int,
)

/**
 * OpenGL ES 3.0 renderer for the 27-cubie beveled Rubik's cube supporting [ScramblerCubeStyle]
 * (`STICKERED`, `STICKERLESS` with smooth linear-RGB bevel blends, and `GHOST` frosted acrylic
 * using clean two-pass alpha blending).
 */
internal class Cube3DGLRenderer(
  initialState: Cube3DRenderState = Cube3DRenderState(),
) : GLSurfaceView.Renderer {
  @Volatile private var renderState: Cube3DRenderState = initialState
  @Volatile private var marginPx: Float = 0f

  private var programId: Int = 0
  private val meshBuffersByStyle: MutableMap<ScramblerCubeStyle, MeshBuffers> = mutableMapOf()

  private var uMvpLocation: Int = -1
  private var uModelViewLocation: Int = -1
  private var uNormalMatrixLocation: Int = -1
  private var uSliceRotationMatrixLocation: Int = -1
  private var uSliceMaskAxisLocation: Int = -1
  private var uKeyLightDirLocation: Int = -1
  private var uPlasticColorLocation: Int = -1
  private var uCoreColorLocation: Int = -1
  private var uStickerColorsLocation: Int = -1
  private var uIsDarkThemeLocation: Int = -1
  private var uStyleModeLocation: Int = -1

  private var viewportWidth: Int = 0
  private var viewportHeight: Int = 0

  private val projectionMatrix = FloatArray(16)
  private val yawMatrix = FloatArray(16)
  private val pitchMatrix = FloatArray(16)
  private val rotationMatrix = FloatArray(16)
  private val sliceRotationMatrix = FloatArray(16)
  private val modelViewMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)
  private val normalMatrix = FloatArray(9)

  fun updateState(next: Cube3DRenderState, strokeMarginPx: Float) {
    renderState = next
    marginPx = strokeMarginPx
  }

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthFunc(GLES30.GL_LEQUAL)
    GLES30.glEnable(GLES30.GL_CULL_FACE)
    GLES30.glCullFace(GLES30.GL_BACK)
    GLES30.glFrontFace(GLES30.GL_CCW)

    val vertexShader = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER_SOURCE)
    val fragmentShader = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER_SOURCE)
    programId = linkProgram(vertexShader, fragmentShader)
    GLES30.glDeleteShader(vertexShader)
    GLES30.glDeleteShader(fragmentShader)

    uMvpLocation = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
    uModelViewLocation = GLES30.glGetUniformLocation(programId, "uModelViewMatrix")
    uNormalMatrixLocation = GLES30.glGetUniformLocation(programId, "uNormalMatrix")
    uSliceRotationMatrixLocation = GLES30.glGetUniformLocation(programId, "uSliceRotationMatrix")
    uSliceMaskAxisLocation = GLES30.glGetUniformLocation(programId, "uSliceMaskAxis")
    uKeyLightDirLocation = GLES30.glGetUniformLocation(programId, "uKeyLightDir")
    uPlasticColorLocation = GLES30.glGetUniformLocation(programId, "uPlasticColor")
    uCoreColorLocation = GLES30.glGetUniformLocation(programId, "uCoreColor")
    uStickerColorsLocation = GLES30.glGetUniformLocation(programId, "uStickerColors")
    uIsDarkThemeLocation = GLES30.glGetUniformLocation(programId, "uIsDarkTheme")
    uStyleModeLocation = GLES30.glGetUniformLocation(programId, "uStyleMode")

    meshBuffersByStyle.clear()
    for (style in ScramblerCubeStyle.entries) {
      meshBuffersByStyle[style] = uploadMesh(buildCube3DMesh(style))
    }
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    viewportWidth = width.coerceAtLeast(1)
    viewportHeight = height.coerceAtLeast(1)
    GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    val cameraParams =
      calculateCube3DCameraParams(
        zoom = renderState.zoomFactor,
        canvasSizePx = minOf(viewportWidth, viewportHeight).toFloat(),
        strokeMarginPx = marginPx,
      )
    updateProjectionMatrix(cameraParams.focalLengthPx)
  }

  override fun onDrawFrame(gl: GL10?) {
    val state = renderState
    val bg = state.backgroundColor
    GLES30.glClearColor(bg.red, bg.green, bg.blue, 1f)
    GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

    val buffers = meshBuffersByStyle[state.cubeStyle] ?: return
    if (programId == 0 || buffers.vaoId == 0 || buffers.indexCount == 0) return

    val cameraParams =
      calculateCube3DCameraParams(
        zoom = state.zoomFactor,
        canvasSizePx = minOf(viewportWidth, viewportHeight).toFloat(),
        strokeMarginPx = marginPx,
      )
    updateProjectionMatrix(cameraParams.focalLengthPx)

    // Match OrbitRotation: yaw around +Y first, then pitch around +X, then translate camera back.
    Matrix.setRotateM(yawMatrix, 0, state.yawDegrees, 0f, 1f, 0f)
    Matrix.setRotateM(pitchMatrix, 0, clampPitchDegrees(state.pitchDegrees), 1f, 0f, 0f)
    Matrix.multiplyMM(rotationMatrix, 0, pitchMatrix, 0, yawMatrix, 0)
    Matrix.setIdentityM(modelViewMatrix, 0)
    Matrix.translateM(modelViewMatrix, 0, 0f, 0f, -cameraParams.cameraDistance)
    Matrix.multiplyMM(modelViewMatrix, 0, modelViewMatrix, 0, rotationMatrix, 0)
    Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, modelViewMatrix, 0)

    if (state.sliceAngleDegrees != 0f) {
      Matrix.setRotateM(
        sliceRotationMatrix,
        0,
        state.sliceAngleDegrees,
        state.sliceAxis.x,
        state.sliceAxis.y,
        state.sliceAxis.z,
      )
    } else {
      Matrix.setIdentityM(sliceRotationMatrix, 0)
    }

    // Upper-left 3x3 of an orthonormal rotation matrix is its own inverse-transpose.
    normalMatrix[0] = rotationMatrix[0]
    normalMatrix[1] = rotationMatrix[1]
    normalMatrix[2] = rotationMatrix[2]
    normalMatrix[3] = rotationMatrix[4]
    normalMatrix[4] = rotationMatrix[5]
    normalMatrix[5] = rotationMatrix[6]
    normalMatrix[6] = rotationMatrix[8]
    normalMatrix[7] = rotationMatrix[9]
    normalMatrix[8] = rotationMatrix[10]

    val styleMode =
      when (state.cubeStyle) {
        ScramblerCubeStyle.STICKERED -> 0
        ScramblerCubeStyle.STICKERLESS -> 1
        ScramblerCubeStyle.GHOST -> 2
      }

    GLES30.glUseProgram(programId)
    GLES30.glUniformMatrix4fv(uMvpLocation, 1, false, mvpMatrix, 0)
    GLES30.glUniformMatrix4fv(uModelViewLocation, 1, false, modelViewMatrix, 0)
    GLES30.glUniformMatrix3fv(uNormalMatrixLocation, 1, false, normalMatrix, 0)
    GLES30.glUniformMatrix4fv(uSliceRotationMatrixLocation, 1, false, sliceRotationMatrix, 0)
    GLES30.glUniform3f(
      uSliceMaskAxisLocation,
      state.sliceMaskAxis.x,
      state.sliceMaskAxis.y,
      state.sliceMaskAxis.z,
    )
    GLES30.glUniform3f(
      uKeyLightDirLocation,
      LIGHT_DIRECTION.x,
      LIGHT_DIRECTION.y,
      LIGHT_DIRECTION.z,
    )
    GLES30.glUniform3f(
      uPlasticColorLocation,
      state.plasticColor.red,
      state.plasticColor.green,
      state.plasticColor.blue,
    )
    GLES30.glUniform3f(
      uCoreColorLocation,
      state.coreColor.red,
      state.coreColor.green,
      state.coreColor.blue,
    )
    GLES30.glUniform3fv(uStickerColorsLocation, CUBE_3D_STICKER_COUNT, state.stickerRgb, 0)
    GLES30.glUniform1f(uIsDarkThemeLocation, if (state.isDarkTheme) 1f else 0f)
    GLES30.glUniform1i(uStyleModeLocation, styleMode)

    GLES30.glBindVertexArray(buffers.vaoId)
    if (state.cubeStyle == ScramblerCubeStyle.GHOST) {
      GLES30.glEnable(GLES30.GL_BLEND)
      GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
      GLES30.glDepthMask(false)
      // Pass 1: back-facing exterior shells first so back stickers read clearly through the cube.
      GLES30.glCullFace(GLES30.GL_FRONT)
      GLES30.glDrawElements(GLES30.GL_TRIANGLES, buffers.indexCount, GLES30.GL_UNSIGNED_INT, 0)
      // Pass 2: front-facing exterior shells on top.
      GLES30.glCullFace(GLES30.GL_BACK)
      GLES30.glDrawElements(GLES30.GL_TRIANGLES, buffers.indexCount, GLES30.GL_UNSIGNED_INT, 0)
      GLES30.glDepthMask(true)
      GLES30.glDisable(GLES30.GL_BLEND)
    } else {
      GLES30.glDisable(GLES30.GL_BLEND)
      GLES30.glDepthMask(true)
      GLES30.glCullFace(GLES30.GL_BACK)
      GLES30.glDrawElements(GLES30.GL_TRIANGLES, buffers.indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }
    GLES30.glBindVertexArray(0)
  }

  private fun updateProjectionMatrix(focalPx: Float) {
    val halfWidth = viewportWidth / 2f
    val halfHeight = viewportHeight / 2f
    if (halfWidth <= 0f || halfHeight <= 0f) return

    Matrix.setIdentityM(projectionMatrix, 0)
    projectionMatrix[0] = focalPx / halfWidth
    projectionMatrix[5] = focalPx / halfHeight
    projectionMatrix[10] = -(FAR_PLANE + NEAR_PLANE) / (FAR_PLANE - NEAR_PLANE)
    projectionMatrix[11] = -1f
    projectionMatrix[14] = -(2f * FAR_PLANE * NEAR_PLANE) / (FAR_PLANE - NEAR_PLANE)
    projectionMatrix[15] = 0f
  }

  private fun uploadMesh(mesh: Cube3DMesh): MeshBuffers {
    val vao = IntArray(1)
    val buffers = IntArray(2)
    GLES30.glGenVertexArrays(1, vao, 0)
    GLES30.glGenBuffers(2, buffers, 0)
    val vaoId = vao[0]
    val vboId = buffers[0]
    val iboId = buffers[1]

    val vertexBuffer =
      ByteBuffer.allocateDirect(mesh.vertices.size * BYTES_PER_FLOAT)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(mesh.vertices)
    vertexBuffer.position(0)

    val indexBuffer =
      ByteBuffer.allocateDirect(mesh.indices.size * BYTES_PER_INT)
        .order(ByteOrder.nativeOrder())
        .asIntBuffer()
        .put(mesh.indices)
    indexBuffer.position(0)

    val stride = CUBE_3D_FLOATS_PER_VERTEX * BYTES_PER_FLOAT
    GLES30.glBindVertexArray(vaoId)

    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      mesh.vertices.size * BYTES_PER_FLOAT,
      vertexBuffer,
      GLES30.GL_STATIC_DRAW,
    )

    GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboId)
    GLES30.glBufferData(
      GLES30.GL_ELEMENT_ARRAY_BUFFER,
      mesh.indices.size * BYTES_PER_INT,
      indexBuffer,
      GLES30.GL_STATIC_DRAW,
    )

    // location 0: position (vec3)
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)

    // location 1: normal (vec3)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * BYTES_PER_FLOAT)

    // location 2: materialId (float)
    GLES30.glEnableVertexAttribArray(2)
    GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 6 * BYTES_PER_FLOAT)

    // location 3: stickerSlots (vec3)
    GLES30.glEnableVertexAttribArray(3)
    GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 7 * BYTES_PER_FLOAT)

    // location 4: cubieGrid (vec3)
    GLES30.glEnableVertexAttribArray(4)
    GLES30.glVertexAttribPointer(4, 3, GLES30.GL_FLOAT, false, stride, 10 * BYTES_PER_FLOAT)

    // location 5: ao (float)
    GLES30.glEnableVertexAttribArray(5)
    GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, 13 * BYTES_PER_FLOAT)

    GLES30.glBindVertexArray(0)
    return MeshBuffers(
      vaoId = vaoId,
      vboId = vboId,
      iboId = iboId,
      indexCount = mesh.indices.size,
    )
  }

  private fun compileShader(type: Int, source: String): Int {
    val shader = GLES30.glCreateShader(type)
    GLES30.glShaderSource(shader, source)
    GLES30.glCompileShader(shader)
    val compiled = IntArray(1)
    GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
    if (compiled[0] == 0) {
      val log = GLES30.glGetShaderInfoLog(shader)
      GLES30.glDeleteShader(shader)
      throw IllegalStateException("Failed to compile shader: $log")
    }
    return shader
  }

  private fun linkProgram(vertexShader: Int, fragmentShader: Int): Int {
    val program = GLES30.glCreateProgram()
    GLES30.glAttachShader(program, vertexShader)
    GLES30.glAttachShader(program, fragmentShader)
    GLES30.glLinkProgram(program)
    val linked = IntArray(1)
    GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linked, 0)
    if (linked[0] == 0) {
      val log = GLES30.glGetProgramInfoLog(program)
      GLES30.glDeleteProgram(program)
      throw IllegalStateException("Failed to link GL program: $log")
    }
    return program
  }
}
