package com.vertex.shooter.graphics;

/** GLSL ES 3.00. */
public final class Shaders {
    private Shaders() {}

    public static final String VERTEX =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNormal;\n" +
            "layout(location=2) in vec2 aUv;\n" +
            "layout(location=3) in vec3 aColor;\n" +
            "layout(location=4) in vec3 aParam;\n" +   // capa, emisión, tinte
            "layout(location=5) in mat4 iModel;\n" +
            "layout(location=9) in vec4 iTint;\n" +
            "uniform mat4 uViewProj;\n" +
            "uniform mat4 uLightViewProj;\n" +
            "uniform mat4 uDynamicViewProj;\n" +
            "out vec4 vDynamic;\n" +
            "out vec3 vWorld;\n" +
            "out vec3 vNormal;\n" +
            "out vec2 vUv;\n" +
            "out vec3 vColor;\n" +
            "out vec4 vShadow;\n" +
            "flat out float vLayer;\n" +
            "out float vEmissive;\n" +
            "out float vExtra;\n" +
            "void main() {\n" +
            "  vec4 world = iModel * vec4(aPos, 1.0);\n" +
            "  vWorld = world.xyz;\n" +
            "  vNormal = mat3(iModel) * aNormal;\n" +
            "  vUv = aUv;\n" +
            "  vColor = aColor * mix(vec3(1.0), iTint.rgb, aParam.z);\n" +
            "  vLayer = aParam.x;\n" +
            "  vEmissive = aParam.y;\n" +
            "  vExtra = iTint.a;\n" +
            "  vShadow = uLightViewProj * vec4(world.xyz + normalize(vNormal) * 0.05, 1.0);\n" +
            "  vDynamic = uDynamicViewProj * vec4(world.xyz + normalize(vNormal) * 0.05, 1.0);\n" +
            "  gl_Position = uViewProj * world;\n" +
            "}\n";

    public static final String FRAGMENT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "precision mediump sampler2DArray;\n" +
            "precision highp sampler2DShadow;\n" +
            "in vec3 vWorld;\n" +
            "in vec3 vNormal;\n" +
            "in vec2 vUv;\n" +
            "in vec3 vColor;\n" +
            "in vec4 vShadow;\n" +
            "flat in float vLayer;\n" +
            "in float vEmissive;\n" +
            "in float vExtra;\n" +
            "uniform sampler2DArray uTextures;\n" +
            "uniform sampler2DShadow uShadowMap;\n" +
            "uniform int uMode;\n" +           // 0 sólido, 1 translúcido, 2 luz aditiva
            "uniform float uUseShadow;\n" +
            "uniform float uFog;\n" +
            "uniform float uSpecular;\n" +
            "uniform float uOcclusion;\n" +
            "uniform vec3 uSun;\n" +
            "uniform vec3 uEye;\n" +
            "uniform vec3 uFlashPos;\n" +
            "uniform vec3 uFlashColor;\n" +
            "uniform sampler2D uGround;\n" +      // sombra de contacto vista desde arriba
            "uniform sampler2DShadow uDynamicMap;\n" +
            "uniform float uDynamic;\n" +
            "uniform float uRim;\n" +
            "uniform vec2 uInvSize;\n" +
            "in vec4 vDynamic;\n" +
            "out vec4 fragColor;\n" +
            "float shadow() {\n" +
            "  vec3 p = vShadow.xyz / vShadow.w * 0.5 + 0.5;\n" +
            "  if (p.x <= 0.0 || p.x >= 1.0 || p.y <= 0.0 || p.y >= 1.0 || p.z >= 1.0) return 1.0;\n" +
            "  float t = 0.0006, s = 0.0;\n" +
            "  s += texture(uShadowMap, vec3(p.xy + vec2(-t, -t), p.z - 0.0012));\n" +
            "  s += texture(uShadowMap, vec3(p.xy + vec2(t, -t), p.z - 0.0012));\n" +
            "  s += texture(uShadowMap, vec3(p.xy + vec2(-t, t), p.z - 0.0012));\n" +
            "  s += texture(uShadowMap, vec3(p.xy + vec2(t, t), p.z - 0.0012));\n" +
            "  return s * 0.25;\n" +
            "}\n" +
            "float moving() {\n" +
            "  vec3 p = vDynamic.xyz / vDynamic.w * 0.5 + 0.5;\n" +
            "  if (p.x <= 0.0 || p.x >= 1.0 || p.y <= 0.0 || p.y >= 1.0 || p.z >= 1.0) return 1.0;\n" +
            "  float t = 0.0007, z = p.z - 0.0016;\n" +
            "  return 0.25 * (texture(uDynamicMap, vec3(p.xy + vec2(-t, -t), z)) + texture(uDynamicMap, vec3(p.xy + vec2(t, -t), z))\n" +
            "      + texture(uDynamicMap, vec3(p.xy + vec2(-t, t), z)) + texture(uDynamicMap, vec3(p.xy + vec2(t, t), z)));\n" +
            "}\n" +
            "vec3 grade(vec3 c) {\n" +            // saturación, contraste y viñeta
            "  c = clamp(mix(vec3(dot(c, vec3(0.299, 0.587, 0.114))), c, 1.13), 0.0, 1.0);\n" +
            "  c = mix(c, c * c * (3.0 - 2.0 * c), 0.22);\n" +
            "  vec2 q = gl_FragCoord.xy * uInvSize - 0.5;\n" +
            "  return c * (1.0 - dot(q, q) * 0.26);\n" +
            "}\n" +
            "void main() {\n" +
            "  if (uMode == 1) { fragColor = vec4(vColor, vExtra); return; }\n" +
            "  if (uMode == 2) { fragColor = vec4(vColor, 1.0); return; }\n" +
            "  vec3 n = normalize(vNormal);\n" +
            "  vec3 base = texture(uTextures, vec3(vUv, vLayer)).rgb * vColor;\n" +
            "  float ndl = max(dot(n, uSun), 0.0);\n" +
            "  float lit = uUseShadow > 0.5 && ndl > 0.0 ? shadow() : 1.0;\n" +
            "  if (uDynamic > 0.5 && ndl > 0.0) lit = min(lit, moving());\n" +
            "  vec3 ambient = mix(vec3(0.40, 0.34, 0.29), vec3(0.54, 0.62, 0.78), n.y * 0.5 + 0.5);\n" +
            "  vec3 color = base * (ambient + vec3(1.0, 0.89, 0.70) * ndl * lit * 0.88);\n" +
            "  vec3 toEye = uEye - vWorld;\n" +
            "  float dist = length(toEye);\n" +
            "  if (uSpecular > 0.5 && (vLayer == 7.0 || vLayer == 5.0 || vLayer == 0.0)) {\n" +
            "    vec3 h = normalize(uSun + toEye / max(dist, 0.001));\n" +
            "    color += vec3(1.0, 0.93, 0.8) * pow(max(dot(n, h), 0.0), 30.0) * lit * (vLayer == 0.0 ? 0.16 : 0.34);\n" +
            "  }\n" +
            "  if (uOcclusion > 0.5) {\n" +
            "    if (n.y < 0.5) color *= mix(0.78, 1.0, smoothstep(0.0, 0.9, vWorld.y));\n" +
            "    if (vWorld.y < 1.4 && abs(vWorld.x) < 21.0 && abs(vWorld.z) < 21.0)\n" +
            "      color *= mix(texture(uGround, vWorld.xz / 42.0 + 0.5).r, 1.0, smoothstep(0.05, 1.3, vWorld.y));\n" +
            "  }\n" +
            "  if (uRim > 0.0) color += vec3(0.55, 0.66, 0.88) * pow(1.0 - max(dot(n, toEye / max(dist, 0.001)), 0.0), 3.0) * uRim;\n" +
            "  vec3 toFlash = uFlashPos - vWorld;\n" +
            "  float fd = length(toFlash);\n" +
            "  color += base * uFlashColor * (0.3 + 0.7 * max(dot(n, toFlash / max(fd, 0.001)), 0.0)) / (1.0 + fd * fd * 0.35);\n" +
            "  color = mix(color, base * 1.2, vEmissive);\n" +
            "  color = mix(color, vec3(1.0, 0.95, 0.92), vExtra);\n" +
            "  float fog = uFog * clamp((dist - 24.0) / 90.0, 0.0, 0.7);\n" +
            "  color = mix(color, vec3(0.75, 0.80, 0.86), fog);\n" +
            "  fragColor = vec4(grade(color), 1.0);\n" +
            "}\n";

    public static final String SKY_VERTEX =
            "#version 300 es\n" +
            "uniform vec3 uRight;\n" +
            "uniform vec3 uUp;\n" +
            "uniform vec3 uForward;\n" +
            "out vec3 vRay;\n" +
            "void main() {\n" +
            "  vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)) * 2.0 - 1.0;\n" +
            "  vRay = uForward + uRight * p.x + uUp * p.y;\n" +
            "  gl_Position = vec4(p, 1.0, 1.0);\n" +
            "}\n";

    public static final String SKY_FRAGMENT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec3 vRay;\n" +
            "uniform vec3 uSun;\n" +
            "uniform float uTime;\n" +
            "out vec4 fragColor;\n" +
            "float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n" +
            "float noise(vec2 p) {\n" +
            "  vec2 i = floor(p), f = fract(p);\n" +
            "  f = f * f * (3.0 - 2.0 * f);\n" +
            "  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),\n" +
            "             mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);\n" +
            "}\n" +
            "void main() {\n" +
            "  vec3 d = normalize(vRay);\n" +
            "  vec3 horizon = vec3(0.80, 0.84, 0.88);\n" +
            "  vec3 color = mix(horizon, vec3(0.27, 0.50, 0.84), pow(clamp(d.y * 1.6, 0.0, 1.0), 0.65));\n" +
            "  float sun = max(dot(d, uSun), 0.0);\n" +
            "  color += vec3(1.0, 0.85, 0.55) * (pow(sun, 900.0) * 1.2 + pow(sun, 24.0) * 0.22);\n" +
            "  if (d.y > 0.02) {\n" +
            "    vec2 p = d.xz / (d.y + 0.18) * 1.6 + vec2(uTime * 0.012, 0.0);\n" +
            "    float n = noise(p) * 0.55 + noise(p * 2.3) * 0.28 + noise(p * 5.1) * 0.17;\n" +
            "    float cloud = smoothstep(0.52, 0.78, n) * smoothstep(0.02, 0.2, d.y);\n" +
            "    color = mix(color, vec3(1.0, 0.97, 0.93), cloud * 0.85);\n" +
            "  }\n" +
            "  float a = atan(d.z, d.x);\n" +
            "  float ridge = 0.07 + noise(vec2(a * 7.0, 1.0)) * 0.09 + noise(vec2(a * 23.0, 4.0)) * 0.025;\n" +
            "  if (d.y < ridge) color = mix(vec3(0.50, 0.58, 0.70), horizon, clamp(1.0 - d.y / ridge, 0.0, 1.0) * 0.6);\n" +
            "  fragColor = vec4(color, 1.0);\n" +
            "}\n";

    public static final String DEPTH_VERTEX =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=5) in mat4 iModel;\n" +
            "uniform mat4 uViewProj;\n" +
            "void main() { gl_Position = uViewProj * iModel * vec4(aPos, 1.0); }\n";

    public static final String DEPTH_FRAGMENT =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "void main() {}\n";

    /** Dirección hacia el sol, normalizada. */
    public static final float[] SUN = {0.4558f, 0.7595f, 0.4642f};
    /** Sol para el arma en primera persona, en coordenadas de cámara. */
    public static final float[] VIEW_SUN = {0.3244f, 0.8111f, 0.4867f};

    /** Cámara del sol que cubre el mapa para el mapa de sombras. */
    public static Mat4 lightMatrix() {
        Mat4 view = new Mat4().lookAt(SUN[0] * 60, SUN[1] * 60, SUN[2] * 60, 0, 0, 0);
        return new Mat4().mul(new Mat4().ortho(31, 20, 110), view);
    }
}
