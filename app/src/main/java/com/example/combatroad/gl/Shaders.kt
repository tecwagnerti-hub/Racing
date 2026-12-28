package com.example.combatroad.gl

object Shaders {

    const val SHADOW_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;

uniform mat4 uLightMvpMatrix;

void main() {
    gl_Position = uLightMvpMatrix * vec4(aPosition, 1.0);
}
"""

    const val SHADOW_FRAGMENT = """#version 300 es
precision mediump float;

void main() {
    // Depth-only pass
}
"""

    const val LIT_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;
layout(location = 3) in vec4 aColor;

uniform mat4 uMvpMatrix;
uniform mat4 uModelMatrix;
uniform mat3 uNormalMatrix;
uniform vec2 uUvScale;
uniform mat4 uLightSpaceMatrix;
uniform mediump int uShadowEnabled;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vTexCoord;
out vec4 vVertexColor;
out highp vec4 vShadowCoord;

void main() {
    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
    vec3 rawN = uNormalMatrix * aNormal;
    float nLenSq = dot(rawN, rawN);
    vec3 wNorm = (nLenSq > 0.00001) ? (rawN * inversesqrt(nLenSq)) : vec3(0.0, 1.0, 0.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = wNorm;
    vTexCoord = aTexCoord * uUvScale;
    vVertexColor = aColor;
    if (uShadowEnabled == 1) {
        vShadowCoord = uLightSpaceMatrix * vec4(worldPos.xyz + wNorm * 0.08, 1.0);
    } else {
        vShadowCoord = vec4(0.0);
    }
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
"""

    const val LIT_FRAGMENT = """#version 300 es
precision mediump float;

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vTexCoord;
in vec4 vVertexColor;
in highp vec4 vShadowCoord;

uniform sampler2D uTexture;
uniform int uUseTexture;
uniform int uUseVertexColor;

uniform vec4 uBaseColor;
uniform vec3 uEmissiveColor;
uniform float uRoughness;
uniform float uMetalness;
uniform float uHitFlash;
uniform float uOpacity;

uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uHemiSkyColor;
uniform vec3 uHemiGroundColor;
uniform float uAmbientIntensity;
uniform vec3 uSkyTopColor;
uniform vec3 uSkyHorizonColor;
uniform float uWetness;
uniform float uCarPaintBoost;

uniform vec3 uCameraPos;
uniform vec3 uFogColor;
uniform float uFogNear;
uniform float uFogFar;
uniform float uFogExpDensity;

uniform vec3 uHeadlightPos;
uniform vec3 uHeadlightDir;
uniform float uHeadlightStrength;

uniform int uTunnelLightCount;
uniform vec3 uTunnelLights[6];
uniform vec3 uTunnelLightColor;
uniform float uStudioMode;
uniform int uDetailedLighting;
uniform float uSilhouette;

uniform highp sampler2D uShadowMap;
uniform mediump int uShadowEnabled;
uniform highp float uShadowTexelSize;
uniform float uShadowStrength;

out vec4 fragColor;

vec3 safeNorm(vec3 v, vec3 fallback) {
    float lenSq = dot(v, v);
    return (lenSq > 0.00001) ? (v * inversesqrt(lenSq)) : fallback;
}

float sampleSunShadow(highp vec4 shadowCoord, float ndl) {
    if (uShadowEnabled != 1 || shadowCoord.w <= 0.0) return 1.0;
    if (ndl <= -0.15) return 0.25;
    highp vec3 proj = shadowCoord.xyz / shadowCoord.w;
    highp vec3 uv = proj * 0.5 + 0.5;
    if (uv.x <= 0.004 || uv.x >= 0.996 || uv.y <= 0.004 || uv.y >= 0.996 || uv.z >= 0.998 || uv.z <= 0.001) {
        return 1.0;
    }

    // Soft fade near the edges of the directional shadow frustum so there is never a harsh square border
    float edgeX = min(uv.x, 1.0 - uv.x);
    float edgeY = min(uv.y, 1.0 - uv.y);
    float edgeFade = smoothstep(0.0, 0.14, min(edgeX, edgeY));

    highp float bias = max(0.00045, 0.0017 * (1.0 - max(ndl, 0.0)));
    highp float currentDepth = uv.z - bias;
    highp float texel = uShadowTexelSize * 1.35;

    // Fast rotated 4-tap PCF using textureLod so derivatives are never undefined in conditional branches
    float lit = 0.0;
    lit += (currentDepth <= textureLod(uShadowMap, uv.xy + vec2(-0.37, -0.82) * texel, 0.0).r) ? 1.0 : 0.0;
    lit += (currentDepth <= textureLod(uShadowMap, uv.xy + vec2( 0.82, -0.37) * texel, 0.0).r) ? 1.0 : 0.0;
    lit += (currentDepth <= textureLod(uShadowMap, uv.xy + vec2( 0.37,  0.82) * texel, 0.0).r) ? 1.0 : 0.0;
    lit += (currentDepth <= textureLod(uShadowMap, uv.xy + vec2(-0.82,  0.37) * texel, 0.0).r) ? 1.0 : 0.0;
    float shadow = lit * 0.25;
    return mix(1.0, shadow, edgeFade * uShadowStrength);
}

vec3 sampleEnvSky(vec3 dir, vec3 sunDir) {
    float h = clamp(dir.y * 1.25, 0.0, 1.0);
    vec3 skyCol = mix(uSkyHorizonColor, uSkyTopColor, smoothstep(0.0, 0.72, h));
    // Ground bounce tint below the horizon line
    vec3 gndCol = uHemiGroundColor * 0.75 + uSkyHorizonColor * 0.16;
    vec3 env = mix(gndCol, skyCol, smoothstep(-0.14, 0.04, dir.y));
    // Signature Horizon Chase crisp luminous horizon ribbon wrapping around glossy car panels
    float ribbon = exp(-abs(dir.y - 0.04) * 14.0);
    env += mix(uSkyHorizonColor, uSunColor, 0.45) * (ribbon * 0.62);
    // Sun corona & tight solar disc reflection
    float sunDot = max(dot(dir, sunDir), 0.0001);
    env += uSunColor * (pow(sunDot, 14.0) * 0.35 + pow(sunDot, 96.0) * 1.15);
    return env;
}

void main() {
    vec4 tex = (uUseTexture == 1) ? texture(uTexture, vTexCoord) : vec4(1.0);
    vec4 base = uBaseColor * tex;
    if (uUseVertexColor == 1) {
        base *= vVertexColor;
    }
    float alpha = base.a * uOpacity;
    if (alpha < 0.02) discard;

    vec3 N = safeNorm(vWorldNormal, vec3(0.0, 1.0, 0.0));
    vec3 V = safeNorm(uCameraPos - vWorldPos, vec3(0.0, 0.0, 1.0));
    vec3 L = safeNorm(uSunDir, vec3(0.5, 0.7, 0.5));

    float rawNdl = dot(N, L);
    // Real-time directional shadow factor (1.0 = sunlit, lower = cast shadow)
    float shadowFactor = (uStudioMode > 0.5 || uShadowEnabled != 1) ? 1.0 : sampleSunShadow(vShadowCoord, rawNdl);

    // Horizon Chase warm-key / cool-shadow hemisphere ambient
    float hemi = smoothstep(-0.35, 0.85, N.y);
    vec3 coolSkyTint = mix(uHemiSkyColor, vec3(0.32, 0.44, 0.78), (uStudioMode > 0.5) ? 0.05 : 0.24);
    vec3 shadowLift = mix(vec3(1.0), mix(coolSkyTint * 1.18 + vec3(0.08, 0.10, 0.20), vec3(1.0), 0.52), 1.0 - shadowFactor);
    vec3 ambient = mix(uHemiGroundColor, coolSkyTint, hemi) * (uAmbientIntensity * 0.96) * shadowLift;

    // Stylized wrapped + crisp arcade two-tone diffuse lighting (attenuated by real cast shadows)
    float wrapNdl = max((rawNdl + 0.28) / 1.28, 0.0);
    float twoTone = smoothstep(0.06, 0.22, wrapNdl) * 0.42 + smoothstep(0.46, 0.66, wrapNdl) * 0.58;
    float stepped = mix(
        wrapNdl,
        twoTone,
        (uStudioMode > 0.5) ? 0.14 : ((uCarPaintBoost > 0.5) ? 0.46 : 0.40)
    );
    float directMask = mix(0.24, 1.0, shadowFactor);
    vec3 diffuse = uSunColor * stepped * directMask * (1.0 - 0.28 * uMetalness);

    // Effective wetness makes asphalt/curbs sleek and reflective during rain, storm, sunset, or neon night
    float effRoughness = (uCarPaintBoost > 0.5 || uStudioMode > 0.5)
        ? uRoughness
        : clamp(uRoughness - uWetness * (1.0 - smoothstep(0.76, 0.94, uRoughness)) * 0.42, 0.06, 1.0);

    // Strict Matte Guard: tires (0.95), dirt (0.90), rocks (0.88), rusted steel (0.92+) stay matte
    float matteKill = 1.0 - smoothstep(0.64, 0.90, effRoughness);
    float ndv = max(dot(N, V), 0.0);
    float f1 = 1.0 - ndv;
    float f2 = f1 * f1;
    float fresnelBase = f2 * f2;

    vec3 specular = vec3(0.0);
    vec3 rim = vec3(0.0);
    vec3 envRefl = vec3(0.0);
    float specIntensity = mix(0.10, 0.66, 1.0 - effRoughness) * mix(0.58, 1.08, uMetalness) * matteKill;
    vec3 specTint = mix(vec3(1.0), base.rgb * 0.72 + vec3(0.28), uMetalness * 0.68);

    if (matteKill > 0.005) {
        // Dual-lobe automotive clearcoat specular (broad satin coat + crisp stylized glossy sun streak)
        vec3 H = safeNorm(L + V, N);
        float ndh = max(dot(N, H), 0.0001);
        float shininess = mix(128.0, 14.0, clamp(effRoughness, 0.04, 1.0));
        float specRaw = pow(ndh, shininess);
        float clearcoatLobe = (uCarPaintBoost > 0.1 || uWetness > 0.15)
            ? pow(ndh, 192.0) * (1.0 - smoothstep(0.05, 0.34, effRoughness)) * 1.08
            : 0.0;
        float glossyBand = (uDetailedLighting == 1)
            ? smoothstep(0.40, 0.70, specRaw) * (1.0 - smoothstep(0.20, 0.48, effRoughness)) * (uCarPaintBoost > 0.5 ? 0.30 : 0.16)
            : 0.0;
        specular = uSunColor * specTint * (specRaw * specIntensity + glossyBand + clearcoatLobe) * directMask;

        if (uDetailedLighting == 1) {
            // Crisp arcade silhouette rim catchlight so cars pop cleanly off the slate asphalt
            float fresnelRim = fresnelBase * (1.0 - effRoughness * 0.82) * mix(0.14, 0.50, max(uMetalness, uCarPaintBoost));
            vec3 rimColor = mix(uSkyHorizonColor, vec3(1.0, 0.99, 0.96), 0.58);
            rim = rimColor * fresnelRim * mix(0.65, 1.0, shadowFactor);
        }
    }

    // Showroom Softbox Reflections (garage) OR Real-Time World Sky/Horizon Reflections (racing!)
    if (uStudioMode > 0.5 && matteKill > 0.005) {
        vec3 R = reflect(-V, N);
        float softboxBars = smoothstep(0.28, 0.64, R.y)
            * clamp(1.22 - R.x * R.x * 0.82, 0.25, 1.0)
            * clamp(1.16 - R.z * R.z * 0.72, 0.30, 1.0);
        float hBand = max(0.0, 1.0 - abs(R.y - 0.05) * 4.5);
        float horizonRing = (hBand * hBand) * 0.28;
        float skyBounce = smoothstep(-0.08, 0.72, R.y) * 0.16;
        float g1 = max(1.0 - effRoughness, 0.0);
        float glossMask = g1 * (0.55 + 0.45 * g1);
        float studioFres = mix(0.05, 0.88, fresnelBase) * glossMask;
        float reflEnergy = (softboxBars * 0.85 + horizonRing + skyBounce) * mix(0.32, 1.15, max(glossMask, uMetalness));
        vec3 reflCol = mix(vec3(0.92, 0.96, 1.0), base.rgb * 0.82 + vec3(0.18), uMetalness * 0.75);
        envRefl = reflCol * reflEnergy * (0.30 + studioFres * 1.38) * matteKill;
    } else if (uDetailedLighting == 1 && matteKill > 0.005) {
        vec3 R = reflect(-V, N);
        float g1 = max(1.0 - effRoughness, 0.0);
        float glossMask = g1 * (0.45 + 0.55 * g1);
        float fresnelEnv = mix(0.04, 0.92, fresnelBase);
        if (uCarPaintBoost > 0.05) {
            vec3 skyReflCol = sampleEnvSky(R, L);
            // Vivid lacquered Horizon Chase car body, glass & chrome reflections
            float paintMix = mix(0.28, 0.95, uMetalness);
            vec3 tint = mix(vec3(1.0), base.rgb * 0.55 + vec3(0.45), uMetalness * 0.55);
            float strength = (0.18 + fresnelEnv * 0.95) * glossMask * mix(0.55, 1.0, paintMix) * uCarPaintBoost;
            envRefl = skyReflCol * tint * strength * mix(0.55, 1.0, shadowFactor);
        } else {
            // Fast smooth sky/horizon reflection for asphalt / water / glass facades without heavy exponential ribbon
            float h = clamp(R.y * 1.25, 0.0, 1.0);
            vec3 skyCol = mix(uSkyHorizonColor, uSkyTopColor, smoothstep(0.0, 0.72, h));
            vec3 gndCol = uHemiGroundColor * 0.75 + uSkyHorizonColor * 0.16;
            vec3 envFast = mix(gndCol, skyCol, smoothstep(-0.14, 0.04, R.y));
            float envGain = mix(0.10, 0.58, max(uWetness * 0.85, uMetalness * 0.75));
            float strength = envGain * glossMask * (0.20 + fresnelEnv * 0.80);
            envRefl = envFast * strength * mix(0.60, 1.0, shadowFactor);
        }
    }

    // Player Forward Headlight Dual-Beam (realistic left/right soft projectors on road & walls)
    vec3 headlightContrib = vec3(0.0);
    vec3 headlightSpec = vec3(0.0);
    if (uHeadlightStrength > 0.01) {
        vec3 hFwd = normalize(uHeadlightDir);
        vec3 hRight = normalize(cross(vec3(0.0, 1.0, 0.0), hFwd) + vec3(0.0001, 0.0, 0.0));
        vec3 toCenter = vWorldPos - uHeadlightPos;
        float distC = length(toCenter);
        if (distC < 120.0 && distC > 0.6) {
            vec3 beamAxis = normalize(hFwd + vec3(0.0, -0.068, 0.0));
            vec3 headCol = vec3(1.0, 0.93, 0.78);
            float distFade = (1.0 - smoothstep(62.0, 120.0, distC)) / (1.0 + 0.022 * distC + 0.00045 * distC * distC);
            float beamTotal = 0.0;
            vec3 avgDir = toCenter / distC;
            for (int b = 0; b < 2; b++) {
                float side = (b == 0) ? -0.64 : 0.64;
                vec3 lampPos = uHeadlightPos + hRight * side;
                vec3 toFrag = vWorldPos - lampPos;
                float d = length(toFrag);
                if (d > 0.5) {
                    vec3 dirToFrag = toFrag / d;
                    float coneDot = dot(dirToFrag, beamAxis);
                    float wideLow = smoothstep(0.70, 0.96, coneDot);
                    float coreHigh = smoothstep(0.945, 0.996, coneDot);
                    float groundBias = 1.0 - smoothstep(0.16, 0.58, dirToFrag.y) * 0.60;
                    beamTotal += (wideLow * 0.30 + coreHigh * 0.34) * groundBias;
                }
            }
            float ndlHead = max(dot(N, -avgDir), 0.28);
            float beamFactor = min(beamTotal, 1.05) * distFade * uHeadlightStrength;
            headlightContrib = min(headCol * (beamFactor * ndlHead * 0.92), vec3(0.78));
            if (uDetailedLighting == 1 && matteKill > 0.005) {
                vec3 hHead = safeNorm(-avgDir + V, N);
                float specHead = pow(max(dot(N, hHead), 0.0001), mix(56.0, 14.0, clamp(effRoughness, 0.05, 1.0)));
                headlightSpec = min(headCol * specTint * (specHead * beamFactor * specIntensity * (0.48 + uWetness * 0.38)), vec3(0.45));
            }
        }
    }

    // Tunnel Ceiling Lamps & Night Streetlights (with boosted wet-asphalt specular streaks!)
    vec3 tunnelDiffuse = vec3(0.0);
    vec3 tunnelSpec = vec3(0.0);
    if (uTunnelLightCount > 0) {
        float specBoost = (uStudioMode > 0.5) ? 5.2 : (2.6 + uWetness * 3.2);
        for (int i = 0; i < 6; i++) {
            if (i >= uTunnelLightCount) break;
            vec3 lVec = uTunnelLights[i] - vWorldPos;
            float d2 = dot(lVec, lVec);
            if (d2 < 2116.0 && d2 > 0.0625) {
                float d = sqrt(d2);
                vec3 lDir = lVec / d;
                float atten = (1.0 - smoothstep(18.0, 46.0, d)) / (1.0 + 0.014 * d + 0.0020 * d2);
                float ndl = max(dot(N, lDir), 0.24);
                float spotDown = smoothstep(-0.08, 0.55, -lDir.y);
                float radialFill = max(ndl, 0.34) * mix(0.50, 1.42, spotDown);
                tunnelDiffuse += uTunnelLightColor * (atten * radialFill * 3.1);
                if (uDetailedLighting == 1 && matteKill > 0.005) {
                    vec3 hT = safeNorm(lDir + V, N);
                    float specT = pow(max(dot(N, hT), 0.0001), mix(72.0, 12.0, clamp(effRoughness, 0.05, 1.0)));
                    tunnelSpec += uTunnelLightColor * specTint * (specT * atten * specIntensity * specBoost);
                }
            }
        }
    }

    vec3 litRgb = base.rgb * (ambient + diffuse + headlightContrib + tunnelDiffuse)
        + specular + headlightSpec + tunnelSpec + rim + envRefl + uEmissiveColor;

    if (uStudioMode > 0.5) {
        // Hue-preserving soft-knee highlight compression so car paint never clips or oversaturates
        float luma = dot(litRgb, vec3(0.299, 0.587, 0.114));
        litRgb = mix(vec3(luma), litRgb, 0.98);
        float maxC = max(litRgb.r, max(litRgb.g, litRgb.b));
        if (maxC > 0.78) {
            float targetMax = 0.78 + (maxC - 0.78) / (1.0 + (maxC - 0.78) * 1.65);
            litRgb *= (targetMax / maxC);
        }
    } else {
        // Punchy vibrant arcade color response matching crisp low-poly daylight style
        float luma = dot(litRgb, vec3(0.299, 0.587, 0.114));
        litRgb = max(mix(vec3(luma), litRgb, 1.24), vec3(0.0));
        litRgb = (litRgb * (1.05 + litRgb * 0.24)) / (1.0 + litRgb * 0.30);
    }

    if (uHitFlash > 0.01) {
        litRgb = mix(litRgb, vec3(1.0, 0.42, 0.28), clamp(uHitFlash, 0.0, 1.0));
    }

    // Smooth Horizon Distance Fog so culled far scenery dissolves seamlessly
    float distCam = length(uCameraPos - vWorldPos);
    float linFog = smoothstep(uFogNear, max(uFogNear + 12.0, uFogFar), distCam);
    float expFog = (uFogExpDensity > 0.0001) ? (1.0 - exp(-uFogExpDensity * distCam)) : 0.0;
    float fogFactor = clamp(max(linFog, expFog * 0.55), 0.0, 0.92);

    if (uSilhouette > 0.5) {
        float ndvS = clamp(abs(dot(N, V)), 0.0, 1.0);
        float fresnelS = pow(max(1.0 - ndvS, 0.0001), 3.8);
        float topWrap = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
        vec3 coverBase = mix(vec3(0.004, 0.005, 0.008), vec3(0.012, 0.014, 0.020), topWrap);
        vec3 rimGlow = vec3(0.05, 0.06, 0.09) * fresnelS * 0.14;
        fragColor = vec4(coverBase + rimGlow, 1.0);
        return;
    }

    vec3 finalRgb = mix(litRgb, uFogColor, fogFactor);
    fragColor = vec4(finalRgb, alpha);
}
"""

    const val UNLIT_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aTexCoord;
layout(location = 3) in vec4 aColor;

uniform mat4 uMvpMatrix;
uniform vec2 uUvScale;

out vec2 vTexCoord;
out vec4 vVertexColor;

void main() {
    vTexCoord = aTexCoord * uUvScale;
    vVertexColor = aColor;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
"""

    const val UNLIT_FRAGMENT = """#version 300 es
precision mediump float;

in vec2 vTexCoord;
in vec4 vVertexColor;

uniform sampler2D uTexture;
uniform int uUseTexture;
uniform int uUseVertexColor;
uniform vec4 uColor;

out vec4 fragColor;

void main() {
    vec4 tex = (uUseTexture == 1) ? texture(uTexture, vTexCoord) : vec4(1.0);
    vec4 c = uColor * tex;
    if (uUseVertexColor == 1) c *= vVertexColor;
    if (c.a < 0.01) discard;
    fragColor = c;
}
"""

    const val SKY_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPosition;

uniform mat4 uMvpMatrix;

out vec3 vLocalDir;

void main() {
    vLocalDir = normalize(aPosition);
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
"""

    const val SKY_FRAGMENT = """#version 300 es
precision mediump float;

in vec3 vLocalDir;

uniform vec3 uSkyTopColor;
uniform vec3 uSkyHorizonColor;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform float uSunIntensity;
uniform float uNightFactor;

out vec4 fragColor;

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void main() {
    vec3 d = normalize(vLocalDir);
    vec3 s = normalize(uSunDir);
    float h = clamp(d.y * 1.18, 0.0, 1.0);

    // Multi-stop vibrant sky gradient (bright crisp azure in daylight, warm glow near sunset)
    vec3 midColor = (uNightFactor < 0.2 && s.y > 0.45)
        ? mix(uSkyHorizonColor, uSkyTopColor, 0.46)
        : mix(uSkyHorizonColor, uSkyTopColor, 0.40) * vec3(1.08, 0.97, 1.06);
    vec3 col = mix(uSkyHorizonColor, midColor, smoothstep(0.0, 0.26, h));
    col = mix(col, uSkyTopColor, smoothstep(0.20, 0.86, h));

    // Luminous horizon glow belt
    float horizonGlow = exp(-abs(d.y) * 8.2) * ((uNightFactor < 0.2 && s.y > 0.45) ? 0.28 : 0.44);
    col += mix(uSkyHorizonColor, uSunColor, (uNightFactor < 0.2 && s.y > 0.45) ? 0.20 : 0.52) * horizonGlow;

    // Stylized Sun / Moon Disc + Layered Corona & Atmospheric Scatter
    float sunDot = max(dot(d, s), 0.0001);
    float sunOuterScatter = pow(sunDot, 5.5) * 0.26 * uSunIntensity;
    float sunHalo = pow(sunDot, 16.0) * 0.55 * uSunIntensity;
    float sunInnerHalo = pow(sunDot, 100.0) * 0.65 * uSunIntensity;
    float sunDisc = smoothstep(0.9935, 0.9962, sunDot) * uSunIntensity;

    // Subtle crisp retro scanlines across sunset sun disc when near horizon
    if (s.y < 0.48 && uNightFactor < 0.35 && sunDisc > 0.05) {
        float stripe = smoothstep(-0.22, 0.34, sin(d.y * 240.0));
        float cutMask = mix(1.0, stripe, smoothstep(0.9962, 0.9935, sunDot) * 0.42);
        sunDisc *= cutMask;
    }
    col += uSunColor * (sunOuterScatter + sunHalo + sunInnerHalo + sunDisc * 1.42);

    // Layered distant mountain ridge silhouettes (disabled in bright high-sun coastal daylight where 3D Rio horizon panorama renders)
    bool isBrightCoastal = (uNightFactor < 0.2 && s.y > 0.45);
    if (!isBrightCoastal) {
        float az = atan(d.x, d.z);
        float mtn1 = 0.020 + (0.028 * abs(sin(az * 3.0 + 0.7)) + 0.014 * sin(az * 7.0 - 1.2));
        float mtn2 = 0.010 + (0.020 * abs(cos(az * 4.0 - 0.5)) + 0.008 * cos(az * 11.0));
        if (d.y > -0.02 && d.y < mtn1) {
            vec3 ridgeFar = mix(uSkyHorizonColor * 0.68, uSkyTopColor * 0.48, 0.40);
            col = mix(col, ridgeFar, 0.68);
        }
        if (d.y > -0.03 && d.y < mtn2) {
            vec3 ridgeNear = mix(uSkyHorizonColor * 0.42, vec3(0.08, 0.10, 0.22), 0.52);
            col = mix(col, ridgeNear, 0.76);
        }
    }

    // Stylized two-tone sky clouds (skipped in bright high-sun daylight where crisp 3D faceted low-poly clouds render)
    bool brightDaySky = (uNightFactor < 0.2 && s.y > 0.45);
    if (!brightDaySky && d.y > 0.06 && d.y < 0.88) {
        vec2 cUv = d.xz / (d.y + 0.20) * 1.95;
        float n = valueNoise(cUv) * 0.68 + valueNoise(cUv * 2.4 + vec2(4.2, 1.9)) * 0.32;
        float cloud = smoothstep(0.55, 0.74, n) * smoothstep(0.08, 0.24, d.y) * (1.0 - smoothstep(0.60, 0.88, d.y));
        float sunSide = smoothstep(0.15, 0.88, sunDot);
        vec3 cloudShadow = mix(uSkyTopColor * 0.78, uSkyHorizonColor * 0.88, 0.45);
        vec3 cloudLit = mix(uSkyHorizonColor * 1.18 + uSunColor * 0.32, vec3(1.0, 0.97, 0.92), 0.28);
        vec3 cloudCol = mix(cloudShadow, cloudLit, 0.35 + sunSide * 0.65);
        col = mix(col, cloudCol, cloud * (0.56 - 0.30 * uNightFactor));
    }

    // Twinkling Night Stars
    if (uNightFactor > 0.15 && d.y > 0.06) {
        vec2 grid = floor(d.xz / max(0.14, d.y + 0.32) * 105.0);
        float rnd = hash21(grid);
        if (rnd > 0.985) {
            float starBright = (rnd - 0.985) * 66.0 * uNightFactor * smoothstep(0.06, 0.32, d.y);
            col += vec3(0.86, 0.93, 1.0) * min(1.0, starBright);
        }
    }

    fragColor = vec4(col, 1.0);
}
"""

    const val QUAD_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;

uniform int uMirrorX;

out vec2 vUv;
out vec2 vRawUv;

void main() {
    vRawUv = aUv;
    vUv = (uMirrorX == 1) ? vec2(1.0 - aUv.x, aUv.y) : aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    const val QUAD_FRAGMENT = """#version 300 es
precision mediump float;

in vec2 vUv;
in vec2 vRawUv;

uniform sampler2D uTexture;

out vec4 fragColor;

float sdRoundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    // Aspect-compensated rounded automotive trapezoid rearview mirror mask (slightly narrower on top, wider on bottom!)
    vec2 p = (vRawUv - vec2(0.5)) * vec2(3.8, 1.0);
    float topTaper = mix(1.88, 1.62, smoothstep(-0.46, 0.46, p.y));
    float dist = sdRoundedBox(p, vec2(topTaper, 0.46), 0.21);
    float mask = 1.0 - smoothstep(-0.015, 0.015, dist);
    if (mask < 0.01) discard;

    vec4 tex = texture(uTexture, vUv);
    // Subtle automotive blue-chrome mirror tint, edge vignette & top glass sheen
    vec2 centered = vUv - vec2(0.5);
    float vig = 1.0 - dot(centered, centered) * 0.30;
    float sheen = smoothstep(0.66, 0.98, vRawUv.y) * 0.10;
    vec3 tinted = tex.rgb * vec3(0.96, 0.99, 1.03) * vig + vec3(sheen);

    fragColor = vec4(tinted, mask);
}
"""

    const val PRESENT_VERTEX = """#version 300 es
precision highp float;

layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;

out vec2 vUv;

void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    /**
     * Mobile-optimized fullscreen resolve/present shader with toggleable FXAA edge smoothing
     * and mild sharpening when upscaling from a lower internal render scale.
     */
    const val PRESENT_FRAGMENT = """#version 300 es
precision mediump float;

in vec2 vUv;

uniform sampler2D uTexture;
uniform vec2 uTexelSize;
uniform int uUseFxaa;
uniform float uSpeedBlur;

out vec4 fragColor;

float lumaOf(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec3 applyPeripheralSpeedBlur(vec3 baseCol) {
    if (uSpeedBlur <= 0.01) return baseCol;
    vec2 center = vec2(0.5, 0.52);
    vec2 toEdge = vUv - center;
    float dist = length(toEdge * vec2(1.0, 0.85));
    float mask = smoothstep(0.18, 0.62, dist) * uSpeedBlur;
    if (mask <= 0.005) return baseCol;
    vec2 dir = toEdge * (0.028 * mask);
    vec3 acc = baseCol * 0.40;
    acc += texture(uTexture, clamp(vUv - dir * 0.35, 0.002, 0.998)).rgb * 0.24;
    acc += texture(uTexture, clamp(vUv - dir * 0.72, 0.002, 0.998)).rgb * 0.18;
    acc += texture(uTexture, clamp(vUv - dir * 1.10, 0.002, 0.998)).rgb * 0.11;
    acc += texture(uTexture, clamp(vUv - dir * 1.50, 0.002, 0.998)).rgb * 0.07;
    return acc;
}

void main() {
    vec3 rgbM = texture(uTexture, vUv).rgb;
    if (uUseFxaa == 0) {
        fragColor = vec4(applyPeripheralSpeedBlur(rgbM), 1.0);
        return;
    }

    vec2 dx = vec2(uTexelSize.x, 0.0);
    vec2 dy = vec2(0.0, uTexelSize.y);

    vec3 rgbNW = texture(uTexture, vUv - dx - dy).rgb;
    vec3 rgbNE = texture(uTexture, vUv + dx - dy).rgb;
    vec3 rgbSW = texture(uTexture, vUv - dx + dy).rgb;
    vec3 rgbSE = texture(uTexture, vUv + dx + dy).rgb;

    float lumaM  = lumaOf(rgbM);
    float lumaNW = lumaOf(rgbNW);
    float lumaNE = lumaOf(rgbNE);
    float lumaSW = lumaOf(rgbSW);
    float lumaSE = lumaOf(rgbSE);

    float lumaMin = min(lumaM, min(min(lumaNW, lumaNE), min(lumaSW, lumaSE)));
    float lumaMax = max(lumaM, max(max(lumaNW, lumaNE), max(lumaSW, lumaSE)));
    float lumaRange = lumaMax - lumaMin;

    // Skip smooth flat areas for crisp detail and speed
    if (lumaRange < max(0.0312, lumaMax * 0.125)) {
        fragColor = vec4(applyPeripheralSpeedBlur(rgbM), 1.0);
        return;
    }

    vec2 dir;
    dir.x = -((lumaNW + lumaNE) - (lumaSW + lumaSE));
    dir.y =  ((lumaNW + lumaSW) - (lumaNE + lumaSE));

    float dirReduce = max((lumaNW + lumaNE + lumaSW + lumaSE) * 0.03125, 0.0078125);
    float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
    dir = clamp(dir * rcpDirMin, vec2(-6.0), vec2(6.0)) * uTexelSize;

    vec3 rgbA = 0.5 * (
        texture(uTexture, vUv + dir * (1.0 / 3.0 - 0.5)).rgb +
        texture(uTexture, vUv + dir * (2.0 / 3.0 - 0.5)).rgb
    );
    vec3 rgbB = rgbA * 0.5 + 0.25 * (
        texture(uTexture, vUv + dir * -0.5).rgb +
        texture(uTexture, vUv + dir *  0.5).rgb
    );

    float lumaB = lumaOf(rgbB);
    vec3 outRgb = (lumaB < lumaMin || lumaB > lumaMax) ? rgbA : rgbB;
    fragColor = vec4(applyPeripheralSpeedBlur(outRgb), 1.0);
}
"""
}
