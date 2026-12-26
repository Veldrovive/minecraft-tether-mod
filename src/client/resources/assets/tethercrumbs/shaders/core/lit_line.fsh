#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <tethercrumbs:frame.glsl>
#include <tethercrumbs:waves.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in float across;
layout(location = 3) in float pathDistance;
layout(location = 4) in float along;
layout(location = 5) in vec4 lightColor;

// As wide as the line, and repeated along it. Transparent texels are holes. Its smallest level is its average colour.
uniform sampler2D Sampler0;

layout(location = 0) out vec4 fragColor;

// The fewest texels across the line that a pattern is still drawn with. Below that it gives way to the average colour.
const float MIN_TEXELS_ACROSS = 4.0;

// log2 rounded down, for whole numbers: exact, whatever the precision of log2.
float whole_log2(float value) {
    return floor(log2(value + 0.5));
}

void main() {
    ivec2 size = textureSize(Sampler0, 0);
    // The texels are square on the line.
    vec2 texels = vec2(across * 0.5 + 0.5, along / (2.0 * RibbonRadius)) * float(size.x);
    vec2 perPixel = fwidth(texels);
    float texelsPerPixel = max(perPixel.x, perPixel.y);

    // The level of the texture whose texels are about as large as a pixel, as far as there is one with enough of them.
    float coarsest = max(whole_log2(float(size.x) / MIN_TEXELS_ACROSS), 0.0);
    float level = clamp(floor(log2(max(texelsPerPixel, 1.0))), 0.0, coarsest);
    ivec2 levelSize = max(size >> int(level), ivec2(1));
    vec2 place = vec2(clamp(across * 0.5 + 0.5, 0.0, 1.0), fract(texels.y / float(size.y)));
    vec4 pattern = texelFetch(Sampler0, min(ivec2(place * vec2(levelSize)), levelSize - 1), int(level));

    // 1 where the texels can be made out on the screen, 0 where they are so small that they would only flicker. What makes
    // up a pattern is a few texels long, so it bears up to two a pixel.
    float detail = 1.0 - smoothstep(1.0, 2.2, texelsPerPixel / exp2(level));
    if (pattern.a < 0.5) {
        if (detail > 0.5) {
            discard;
        }
        detail = 0.0;
    }
    vec3 average = texelFetch(Sampler0, ivec2(0), int(whole_log2(float(max(size.x, size.y))))).rgb;
    vec3 color = mix(average, pattern.rgb, detail);

    vec4 lit = vec4(color * wave_brightness(pathDistance), 1.0) * lightColor;
    fragColor = apply_fog(lit, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
