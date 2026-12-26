package com.example.combatroad.gl

object Shaders {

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

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vTexCoord;
out vec4 vVertexColor;

void main() {
    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;
    vWorldNormal = normalize(uNormalMatrix * aNormal);
    vTexCoord = aTexCoord * uUvScale;
    vVertexColor = aColor;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
"""

    const val LIT_FRAGMENT = """#version 300 es
precision mediump float;

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vTexCoord;
in vec4 vVertexColor;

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

out vec4 fragColor;

void main() {
    vec4 tex = (uUseTexture == 1) ? texture(uTexture, vTexCoord) : vec4(1.0);
    vec4 base = uBaseColor * tex;
    if (uUseVertexColor == 1) {
        base *= vVertexColor;
    }
    float alpha = base.a * uOpacity;
    if (alpha < 0.02) discard;

    vec3 N = normalize(vWorldNormal);
    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 L = normalize(uSunDir);

    // Hemisphere ambient lighting (balanced contrast)
    float hemi = smoothstep(-0.35, 0.85, N.y);
    vec3 ambient = mix(uHemiGroundColor, uHemiSkyColor, hemi) * (uAmbientIntensity * 1.02);

    // Stylized wrapped + stepped-smooth diffuse lighting
    float rawNdl = dot(N, L);
    float wrapNdl = max((rawNdl + 0.25) / 1.25, 0.0);
    float stepped = mix(wrapNdl, smoothstep(0.08, 0.28, wrapNdl) * 0.42 + smoothstep(0.45, 0.72, wrapNdl) * 0.58, (uStudioMode > 0.5) ? 0.14 : 0.30);
    vec3 diffuse = uSunColor * stepped * (1.0 - 0.32 * uMetalness);

    // Fast Matte Guard: eliminate plastic/studio sheen on matte rubber tires (0.94+) & rusted steel (0.92+)
    float matteKill = 1.0 - smoothstep(0.60, 0.88, uRoughness);
    vec3 specular = vec3(0.0);
    vec3 rim = vec3(0.0);
    float specIntensity = mix(0.05, 0.42, 1.0 - uRoughness) * mix(0.45, 0.96, uMetalness) * matteKill;
    vec3 specTint = mix(vec3(1.0), base.rgb * 0.75 + vec3(0.25), uMetalness * 0.65);

    if (matteKill > 0.005) {
        // Subtle Automotive Specular Highlight (soft clearcoat without plastic glare)
        vec3 H = normalize(L + V);
        float shininess = mix(96.0, 12.0, clamp(uRoughness, 0.04, 1.0));
        float specRaw = pow(max(dot(N, H), 0.0), shininess);
        float glossyBand = (uDetailedLighting == 1)
            ? smoothstep(0.48, 0.82, specRaw) * (1.0 - smoothstep(0.24, 0.52, uRoughness)) * 0.09
            : 0.0;
        specular = uSunColor * specTint * (specRaw * specIntensity + glossyBand);

        if (uDetailedLighting == 1) {
            // Fast quarter-power horizon rim catchlight (avoids expensive pow() on mobile GPUs)
            float ndv = max(dot(N, V), 0.0);
            float f1 = 1.0 - ndv;
            float f2 = f1 * f1;
            float fresnel = (f2 * f2) * (1.0 - uRoughness * 0.85) * mix(0.06, 0.18, uMetalness);
            vec3 rimColor = mix(uHemiSkyColor, uSunColor, 0.35);
            rim = rimColor * fresnel;
        }
    }

    // Showroom Clearcoat & Chrome Softbox Studio Reflections (fast mobile-friendly approximation)
    vec3 studioRefl = vec3(0.0);
    if (uStudioMode > 0.5 && matteKill > 0.005) {
        float ndv = max(dot(N, V), 0.0);
        vec3 R = reflect(-V, N);
        float softboxBars = smoothstep(0.30, 0.65, R.y)
            * clamp(1.20 - R.x * R.x * 0.85, 0.25, 1.0)
            * clamp(1.15 - R.z * R.z * 0.75, 0.30, 1.0);
        float hBand = max(0.0, 1.0 - abs(R.y - 0.05) * 4.5);
        float horizonRing = (hBand * hBand) * 0.24;
        float skyBounce = smoothstep(-0.08, 0.72, R.y) * 0.14;
        float g1 = max(1.0 - uRoughness, 0.0);
        float glossMask = g1 * (0.55 + 0.45 * g1);
        float f1 = 1.0 - ndv;
        float f2 = f1 * f1;
        float studioFres = mix(0.04, 0.86, f2 * f2) * glossMask;
        float reflEnergy = (softboxBars * 0.80 + horizonRing + skyBounce) * mix(0.30, 1.10, max(glossMask, uMetalness));
        vec3 reflCol = mix(vec3(0.92, 0.95, 1.0), base.rgb * 0.82 + vec3(0.18), uMetalness * 0.75);
        studioRefl = reflCol * reflEnergy * (0.28 + studioFres * 1.32) * matteKill;
    }

    // Player Forward Headlight Dual-Beam (realistic left/right soft projectors on road & walls, no fake cones)
    vec3 headlightContrib = vec3(0.0);
    vec3 headlightSpec = vec3(0.0);
    if (uHeadlightStrength > 0.01) {
        vec3 hFwd = normalize(uHeadlightDir);
        vec3 hRight = normalize(cross(vec3(0.0, 1.0, 0.0), hFwd) + vec3(0.0001, 0.0, 0.0));
        vec3 toCenter = vWorldPos - uHeadlightPos;
        float distC = length(toCenter);
        if (distC < 145.0 && distC > 0.6) {
            vec3 beamAxis = normalize(hFwd + vec3(0.0, -0.055, 0.0));
            vec3 headCol = vec3(1.0, 0.96, 0.87);
            float distFade = (1.0 - smoothstep(82.0, 145.0, distC)) / (1.0 + 0.011 * distC + 0.00022 * distC * distC);
            float beamTotal = 0.0;
            vec3 avgDir = toCenter / distC;
            for (int b = 0; b < 2; b++) {
                float side = (b == 0) ? -0.64 : 0.64;
                vec3 lampPos = uHeadlightPos + hRight * side;
                vec3 toFrag = vWorldPos - lampPos;
                float d = length(toFrag);
                if (d > 0.4) {
                    vec3 dirToFrag = toFrag / d;
                    float coneDot = dot(dirToFrag, beamAxis);
                    float wideLow = smoothstep(0.66, 0.955, coneDot);
                    float coreHigh = smoothstep(0.935, 0.996, coneDot);
                    float groundBias = 1.0 - smoothstep(0.18, 0.62, dirToFrag.y) * 0.55;
                    beamTotal += (wideLow * 0.52 + coreHigh * 0.72) * groundBias;
                }
            }
            float ndlHead = max(dot(N, -avgDir), 0.36);
            float beamFactor = beamTotal * distFade * uHeadlightStrength;
            headlightContrib = headCol * (beamFactor * ndlHead * 3.1);
            if (uDetailedLighting == 1 && matteKill > 0.005) {
                vec3 hHead = normalize(-avgDir + V);
                float specHead = pow(max(dot(N, hHead), 0.0), mix(48.0, 10.0, clamp(uRoughness, 0.05, 1.0)));
                headlightSpec = headCol * specTint * (specHead * beamFactor * specIntensity * 1.45);
            }
        }
    }

    // Tunnel Ceiling Lamps & Night Streetlights (also calibrated showroom overhead fill)
    vec3 tunnelDiffuse = vec3(0.0);
    vec3 tunnelSpec = vec3(0.0);
    if (uTunnelLightCount > 0) {
        float specBoost = (uStudioMode > 0.5) ? 5.2 : 2.2;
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
                    vec3 hT = normalize(lDir + V);
                    float specT = pow(max(dot(N, hT), 0.0), mix(64.0, 10.0, clamp(uRoughness, 0.05, 1.0)));
                    tunnelSpec += uTunnelLightColor * specTint * (specT * atten * specIntensity * specBoost);
                }
            }
        }
    }

    vec3 litRgb = base.rgb * (ambient + diffuse + headlightContrib + tunnelDiffuse)
        + specular + headlightSpec + tunnelSpec + rim + studioRefl + uEmissiveColor;

    if (uStudioMode > 0.5) {
        // Hue-preserving soft-knee highlight compression so car paint never clips or oversaturates
        float luma = dot(litRgb, vec3(0.299, 0.587, 0.114));
        litRgb = mix(vec3(luma), litRgb, 0.96);
        float maxC = max(litRgb.r, max(litRgb.g, litRgb.b));
        if (maxC > 0.74) {
            float targetMax = 0.74 + (maxC - 0.74) / (1.0 + (maxC - 0.74) * 1.75);
            litRgb *= (targetMax / maxC);
        }
    } else {
        // Gentle arcade vibrancy preserving clean light-paint detail
        float luma = dot(litRgb, vec3(0.299, 0.587, 0.114));
        litRgb = mix(vec3(luma), litRgb, 1.04);
    }

    if (uHitFlash > 0.01) {
        litRgb = mix(litRgb, vec3(1.0, 0.42, 0.28), clamp(uHitFlash, 0.0, 1.0));
    }

    // Smooth Horizon Distance Fog so culled far scenery dissolves seamlessly
    float distCam = length(uCameraPos - vWorldPos);
    float linFog = smoothstep(uFogNear, max(uFogNear + 12.0, uFogFar), distCam);
    float expFog = (uFogExpDensity > 0.0001) ? (1.0 - exp(-uFogExpDensity * distCam)) : 0.0;
    float fogFactor = clamp(max(linFog, expFog * 0.82), 0.0, 0.98);

    if (uSilhouette > 0.5) {
        float ndv = clamp(abs(dot(N, V)), 0.0, 1.0);
        float fresnel = pow(1.0 - ndv, 3.8);
        float topWrap = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
        vec3 coverBase = mix(vec3(0.004, 0.005, 0.008), vec3(0.012, 0.014, 0.020), topWrap);
        vec3 rimGlow = vec3(0.05, 0.06, 0.09) * fresnel * 0.14;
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
    float h = clamp(d.y * 1.18, 0.0, 1.0);

    // Multi-stop arcade sky gradient
    vec3 midColor = mix(uSkyHorizonColor, uSkyTopColor, 0.42) * vec3(1.05, 0.96, 1.04);
    vec3 col = mix(uSkyHorizonColor, midColor, smoothstep(0.0, 0.28, h));
    col = mix(col, uSkyTopColor, smoothstep(0.22, 0.88, h));

    // Warm horizon glow band
    float horizonGlow = exp(-abs(d.y) * 9.5) * 0.32;
    col += mix(uSkyHorizonColor, uSunColor, 0.45) * horizonGlow;

    // Stylized Sun / Moon Disc + Retro Corona Rings
    vec3 s = normalize(uSunDir);
    float sunDot = max(dot(d, s), 0.0);
    float sunHalo = pow(sunDot, 16.0) * 0.48 * uSunIntensity;
    float sunInnerHalo = pow(sunDot, 110.0) * 0.55 * uSunIntensity;
    float sunDisc = smoothstep(0.9945, 0.9968, sunDot) * uSunIntensity;

    // Subtle scanlines across sunset sun disc when near horizon
    if (s.y < 0.45 && uNightFactor < 0.35 && sunDisc > 0.05) {
        float stripe = smoothstep(-0.2, 0.35, sin(d.y * 260.0));
        float cutMask = mix(1.0, stripe, smoothstep(0.9968, 0.9945, sunDot) * 0.38);
        sunDisc *= cutMask;
    }
    col += uSunColor * (sunHalo + sunInnerHalo + sunDisc * 1.35);

    // Distant mountain ridge silhouette near y=0..0.06
    float az = atan(d.x, d.z);
    float mtn1 = 0.022 + 0.030 * abs(sin(az * 3.0 + 0.7)) + 0.014 * sin(az * 7.0 - 1.2);
    float mtn2 = 0.014 + 0.022 * abs(cos(az * 4.0 - 0.5)) + 0.008 * cos(az * 11.0);
    if (d.y > -0.02 && d.y < mtn1) {
        vec3 ridgeFar = mix(uSkyHorizonColor * 0.65, uSkyTopColor * 0.45, 0.35);
        col = mix(col, ridgeFar, 0.72);
    }
    if (d.y > -0.03 && d.y < mtn2) {
        vec3 ridgeNear = mix(uSkyHorizonColor * 0.48, vec3(0.08, 0.09, 0.16), 0.45);
        col = mix(col, ridgeNear, 0.85);
    }

    // Stylized Clouds in mid-upper sky
    if (d.y > 0.07) {
        vec2 cUv = d.xz / (d.y + 0.18) * 1.8;
        float n = valueNoise(cUv) * 0.65 + valueNoise(cUv * 2.3 + vec2(4.2, 1.9)) * 0.35;
        float cloud = smoothstep(0.56, 0.76, n) * smoothstep(0.07, 0.24, d.y) * (1.0 - smoothstep(0.58, 0.92, d.y));
        vec3 cloudCol = mix(uSkyHorizonColor * 1.15 + uSunColor * 0.22, uSkyTopColor * 0.95, 0.25);
        col = mix(col, cloudCol, cloud * (0.48 - 0.28 * uNightFactor));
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
    // Aspect-compensated rounded rearview mirror glass mask
    vec2 p = (vRawUv - vec2(0.5)) * vec2(3.2, 1.0);
    float dist = sdRoundedBox(p, vec2(1.56, 0.47), 0.14);
    float mask = 1.0 - smoothstep(-0.015, 0.015, dist);
    if (mask < 0.01) discard;

    vec4 tex = texture(uTexture, vUv);
    // Subtle automotive blue-chrome mirror tint, edge vignette & top glass sheen
    vec2 centered = vUv - vec2(0.5);
    float vig = 1.0 - dot(centered, centered) * 0.34;
    float sheen = smoothstep(0.68, 0.98, vRawUv.y) * 0.08;
    vec3 tinted = tex.rgb * vec3(0.94, 0.98, 1.04) * vig + vec3(sheen);

    // Subtle inner chrome border rim
    float innerRim = smoothstep(-0.045, -0.008, dist) * (1.0 - smoothstep(-0.008, 0.012, dist));
    tinted = mix(tinted, vec3(0.65, 0.85, 0.98), innerRim * 0.38);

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

out vec4 fragColor;

float lumaOf(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

void main() {
    vec3 rgbM = texture(uTexture, vUv).rgb;
    if (uUseFxaa == 0) {
        fragColor = vec4(rgbM, 1.0);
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
        fragColor = vec4(rgbM, 1.0);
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
    fragColor = vec4(outRgb, 1.0);
}
"""
}
