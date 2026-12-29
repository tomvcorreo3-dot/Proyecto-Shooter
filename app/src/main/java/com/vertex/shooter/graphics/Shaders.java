package com.vertex.shooter.graphics;

/** GLSL ES 3.00. Un cubo instanciado dibuja toda la geometría. */
final class Shaders {
    private Shaders() {}

    static final String VERTEX =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNormal;\n" +
            "layout(location=2) in vec3 iCenter;\n" +
            "layout(location=3) in vec3 iSize;\n" +
            "layout(location=4) in vec2 iAngles;\n" +
            "layout(location=5) in vec4 iColor;\n" +
            "uniform mat4 uViewProj;\n" +
            "out vec3 vWorld;\n" +
            "out vec3 vNormal;\n" +
            "out vec3 vLocal;\n" +
            "out vec4 vColor;\n" +
            "vec3 rot(vec3 v, vec2 a) {\n" +
            "  float cp = cos(a.y), sp = sin(a.y), cy = cos(a.x), sy = sin(a.x);\n" +
            "  v = vec3(v.x, v.y * cp - v.z * sp, v.y * sp + v.z * cp);\n" +
            "  return vec3(v.x * cy + v.z * sy, v.y, -v.x * sy + v.z * cy);\n" +
            "}\n" +
            "void main() {\n" +
            "  vec3 world = iCenter + rot(aPos * iSize, iAngles);\n" +
            "  vWorld = world;\n" +
            "  vNormal = rot(aNormal, iAngles);\n" +
            "  vLocal = aPos * iSize;\n" +
            "  vColor = iColor;\n" +
            "  gl_Position = uViewProj * vec4(world, 1.0);\n" +
            "}\n";

    static final String FRAGMENT =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in highp vec3 vWorld;\n" +
            "in vec3 vNormal;\n" +
            "in highp vec3 vLocal;\n" +
            "in vec4 vColor;\n" +
            "uniform highp vec3 uEye;\n" +
            "uniform highp vec3 uFlashPos;\n" +
            "uniform float uFlash;\n" +
            "uniform float uFog;\n" +
            "uniform float uSpecular;\n" +
            "out vec4 fragColor;\n" +
            "void main() {\n" +
            "  vec3 n = normalize(vNormal);\n" +
            "  vec3 sun = normalize(vec3(0.4, 0.8, 0.3));\n" +
            "  float diffuse = max(dot(n, sun), 0.0);\n" +
            "  vec3 color = vColor.rgb * (0.38 + 0.66 * diffuse);\n" +
            // Rejilla procedural: paneles de 1 m, sin texturas en memoria.
            "  highp vec3 g = abs(fract(vWorld + 0.5) - 0.5);\n" +
            "  vec3 mask = 1.0 - abs(n);\n" +
            "  float line = max(max(step(g.x, 0.015) * mask.x, step(g.y, 0.015) * mask.y), step(g.z, 0.015) * mask.z);\n" +
            "  if (max(vLocal.x, -vLocal.x) + max(vLocal.z, -vLocal.z) > 0.9) color *= 1.0 - 0.22 * step(0.5, line);\n" +
            "  highp vec3 toEye = uEye - vWorld;\n" +
            "  float dist = length(toEye);\n" +
            "  if (uSpecular > 0.5) {\n" +
            "    vec3 h = normalize(sun + toEye / max(dist, 0.001));\n" +
            "    color += vec3(0.18) * pow(max(dot(n, h), 0.0), 24.0) * step(0.001, diffuse);\n" +
            "  }\n" +
            "  highp vec3 toFlash = uFlashPos - vWorld;\n" +
            "  float fd = length(toFlash);\n" +
            "  color += uFlash * vec3(1.0, 0.7, 0.35) * max(dot(n, toFlash / max(fd, 0.001)), 0.0) / (1.0 + fd * fd * 0.15);\n" +
            "  color = mix(color, vColor.rgb, vColor.a);\n" +
            "  float fog = uFog * clamp((dist - 10.0) / 28.0, 0.0, 0.8);\n" +
            "  fragColor = vec4(mix(color, vec3(0.09, 0.12, 0.18), fog), 1.0);\n" +
            "}\n";
}
