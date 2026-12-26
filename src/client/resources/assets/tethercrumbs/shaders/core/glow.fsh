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

// As wide as the line, and repeated along it: what is added to the tether colour, and how opaque the line is.
uniform sampler2D Sampler0;

layout(location = 0) out vec4 fragColor;

// The ribbon writes depth, so its faintest fringe must not hide what is drawn after it.
const float MIN_ALPHA = 0.1;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 texels = vec2(across * 0.5 + 0.5, along / (2.0 * RibbonRadius)) * size.x;
    // Only by its width on the screen: by its length, a line that runs away from the camera would lose its bright core.
    float level = log2(max(fwidth(texels.x), 1.0));
    vec4 light = textureLod(Sampler0, texels / size, level);
    if (light.a < MIN_ALPHA) {
        discard;
    }

    float brightness = wave_brightness(pathDistance);
    // The white core goes out faster than the colour: a dimmed white would turn grey instead of deep blue.
    vec3 glow = mix(RibbonColor, vec3(1.0), light.rgb * brightness * brightness);

    fragColor = apply_fog(vec4(glow * brightness, light.a), sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
