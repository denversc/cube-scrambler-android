package com.cubescrambler.app.ui.scrambler

import android.opengl.GLES30

internal const val VERTEX_SHADER_SOURCE =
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

internal const val FRAGMENT_SHADER_SOURCE =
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

internal fun compileShader(type: Int, source: String): Int {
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

internal fun linkProgram(vertexShader: Int, fragmentShader: Int): Int {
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
