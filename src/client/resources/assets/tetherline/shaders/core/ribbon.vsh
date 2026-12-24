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
// The sign of w is the side of the strip, its size how free the line is to wiggle.
layout(location = 1) in vec4 TangentSide;
layout(location = 2) in float PathDistance;
layout(location = 3) in ivec3 CellOrigin;
#ifdef LIT
layout(location = 4) in ivec2 Light;
layout(location = 5) in float Along;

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

// Of the size of w, a signed byte: 1 at a pole, which holds the line, 127 where it hangs free.
float freedom_to_wiggle() {
    return (abs(TangentSide.w) * 127.0 - 1.0) / 126.0;
}

void main() {
    // Integer subtraction first, so the result stays exact far from the world origin.
    vec3 centre = Position + vec3(CellOrigin - CameraBlockPos) + CameraOffset;
    centre.y += wave_lift(PathDistance) * freedom_to_wiggle();

    // Negative behind the camera. The upper limit needs it so: only a width that goes on in proportion to the depth
    // keeps a segment that passes the camera equally wide on the screen up to the edge.
    float depth = -(ViewMat * vec4(centre, 1.0)).z;
    float blocksPerPixel = 2.0 * depth / (abs(ProjMat[1][1]) * ScreenSize.y);
    float halfWidth = max(RibbonRadius, blocksPerPixel * MIN_HALF_WIDTH_PIXELS);
    halfWidth = min(halfWidth, blocksPerPixel * ScreenSize.y * MAX_HALF_WIDTH_OF_HEIGHT);

    // Perpendicular to both the cable and the line of sight: the strip always shows its full width.
    vec3 sideways = cross(TangentSide.xyz, centre);
    float sidewaysLength = length(sideways);
    vec3 offset = sidewaysLength > 1.0e-5 ? sideways / sidewaysLength : vec3(0.0);

    across = sign(TangentSide.w);
    pathDistance = PathDistance;
#ifdef LIT
    lightColor = sample_lightmap(Sampler2, Light);
    along = Along;
#endif
    vec3 corner = centre + offset * across * halfWidth;
    gl_Position = ProjMat * ViewMat * vec4(corner, 1.0);

    sphericalVertexDistance = fog_spherical_distance(centre);
    cylindricalVertexDistance = fog_cylindrical_distance(centre);
}
