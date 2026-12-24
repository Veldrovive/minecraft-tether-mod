#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <tetherline:frame.glsl>
#include <tetherline:waves.glsl>
#ifdef LIT
#include <minecraft:sample_lightmap.glsl>
#endif

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 TangentSide;
layout(location = 2) in float PathDistance;
layout(location = 3) in ivec3 CellOrigin;
// Where on the link the path distance turns from growing to shrinking, from 0 at its start to 1 at its end.
layout(location = 4) in float Fold;
// Where on the link this is, likewise, and how long the link is, as a fraction of MAX_LENGTH.
layout(location = 5) in vec2 PlaceLength;
#ifdef LIT
layout(location = 6) in vec2 Light;

uniform sampler2D Sampler2;
#endif

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out float across;
layout(location = 3) out float pathDistance;
#ifdef LIT
layout(location = 4) out vec4 lightColor;
layout(location = 5) out float along;
#endif

// Below this a distant ribbon would fall between pixels and break up into dots.
const float MIN_HALF_WIDTH_PIXELS = 0.6;
// Above this a ribbon close to the camera, above all the one to the player, would cover the middle of the view. A part
// of the screen's height, so that it looks the same at every resolution.
const float MAX_HALF_WIDTH_OF_HEIGHT = 0.009;

const float TAU = 6.2831853;
// In blocks, as in RibbonShape.
const float MAX_LENGTH = 96.0;

float wave_angle(float pathDistance) {
    return TAU * wave_cycle(pathDistance);
}

// How far the wiggle lifts the line here, in blocks, and how much steeper it makes it, in blocks per block.
//
// It is the wave that runs along the path, less the straight line between its heights at the two poles. So the line stays
// on both, while the wave keeps its size up to the pole and goes on behind it, where the next link takes off the same.
vec2 wiggle() {
    // Negative where no anchor can be reached: a line at rest.
    if (PathDistance < 0.0) {
        return vec2(0.0);
    }
    float place = PlaceLength.x;
    float linkLength = PlaceLength.y * MAX_LENGTH;
    // The path distances of the link's ends. This point's own goes by way of the start up to the fold, then of the end.
    bool grows = place < Fold || Fold == 1.0;
    float start = grows ? PathDistance - place * linkLength : PathDistance + (place - 2.0 * Fold) * linkLength;
    float end = start + (2.0 * Fold - 1.0) * linkLength;

    float angle = wave_angle(PathDistance);
    float atStart = sin(wave_angle(start));
    float atEnd = sin(wave_angle(end));
    // Exactly nothing at the poles, whatever is lost to rounding: the line must not creep on them.
    float lift = place > 0.0 && place < 1.0 ? sin(angle) - mix(atStart, atEnd, place) : 0.0;
    float slope = (grows ? 1.0 : -1.0) * cos(angle) * TAU / WaveSpacing - (atEnd - atStart) / linkLength;
    return WiggleHeight * vec2(lift, slope);
}

void main() {
    // Integer subtraction first, so the result stays exact far from the world origin.
    vec3 centre = Position + vec3(CellOrigin - CameraBlockPos) + CameraOffset;
    vec2 liftAndSlope = wiggle();
    centre.y += liftAndSlope.x;
    // Turned with the line, so that the strip and the pattern on it are not sheared. What this adds to its length, under
    // 1% with the highest wiggle and the default waves, is left out.
    vec3 tangent = TangentSide.xyz + vec3(0.0, liftAndSlope.y, 0.0);

    // Negative behind the camera. The upper limit needs it so: only a width that goes on in proportion to the depth
    // keeps a segment that passes the camera equally wide on the screen up to the edge.
    float depth = -(ViewMat * vec4(centre, 1.0)).z;
    float blocksPerPixel = 2.0 * depth / (abs(ProjMat[1][1]) * ScreenSize.y);
    float halfWidth = max(RibbonRadius, blocksPerPixel * MIN_HALF_WIDTH_PIXELS);
    halfWidth = min(halfWidth, blocksPerPixel * ScreenSize.y * MAX_HALF_WIDTH_OF_HEIGHT);

    // Perpendicular to both the cable and the line of sight: the strip always shows its full width.
    vec3 sideways = cross(tangent, centre);
    float sidewaysLength = length(sideways);
    vec3 offset = sidewaysLength > 1.0e-5 ? sideways / sidewaysLength : vec3(0.0);

    across = TangentSide.w;
    pathDistance = PathDistance;
#ifdef LIT
    lightColor = sample_lightmap(Sampler2, Light);
    along = PlaceLength.x * PlaceLength.y * MAX_LENGTH;
#endif
    vec3 corner = centre + offset * across * halfWidth;
    gl_Position = ProjMat * ViewMat * vec4(corner, 1.0);

    sphericalVertexDistance = fog_spherical_distance(centre);
    cylindricalVertexDistance = fog_cylindrical_distance(centre);
}
