#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <tethercrumbs:frame.glsl>
#ifdef LIT
#include <minecraft:sample_lightmap.glsl>
#endif

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 TangentSide;
layout(location = 2) in float PathDistance;
layout(location = 3) in ivec3 CellOrigin;
// To the nearest anchor, counted in links.
layout(location = 4) in float HopDistance;
// How that changes along the link: 1 where it grows, -1 where it shrinks.
layout(location = 5) in float HopDirection;
// Where on the link this is, from 0 at its start to 1 at its end, and how long it is, as a fraction of MAX_LENGTH.
layout(location = 6) in vec2 PlaceLength;
#ifdef LIT
layout(location = 7) in vec2 Light;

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

const float PI = 3.14159265;
const float TAU = 2.0 * PI;
// In blocks, as in RibbonShape.
const float MAX_LENGTH = 96.0;
// In blocks. A link at least this long wiggles by the full height.
const float FULL_HEIGHT_LENGTH = 12.0;

// How far the wiggle lifts the line here, in blocks, and how much steeper it makes it, in blocks per block.
//
// It is one wave that runs toward the anchor along all links, under an envelope that closes at every pole: there the line
// only turns. The wave goes by the distance in links, so what reaches a pole comes out of the next link at that moment,
// whatever the lengths of the two.
vec2 wiggle() {
    // Negative where no anchor can be reached: a line at rest.
    if (PathDistance < 0.0) {
        return vec2(0.0);
    }
    float place = PlaceLength.x;
    float linkLength = PlaceLength.y * MAX_LENGTH;
    float envelope = sin(PI * place);
    float envelopeSlope = PI * cos(PI * place);
    float angle = TAU * fract(HopDistance / WiggleLength + WigglePhase);
    float wave = sin(angle);
    float waveSlope = TAU / WiggleLength * HopDirection * cos(angle);
    // The full height from FULL_HEIGHT_LENGTH on, and less in proportion on a shorter link.
    float steepness = WiggleHeight / max(linkLength, FULL_HEIGHT_LENGTH);
    float lift = steepness * linkLength * envelope * wave;
    float slope = steepness * (envelopeSlope * wave + envelope * waveSlope);
    return vec2(lift, slope);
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
