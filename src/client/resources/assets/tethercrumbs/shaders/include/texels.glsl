#ifndef TETHERCRUMBS_TEXELS_GLSL
#define TETHERCRUMBS_TEXELS_GLSL

#include <tethercrumbs:frame.glsl>

// Where a point of a line is in a pattern of square texels: x across the line, y along it.
vec2 line_texels(float across, float along, float texelsAcross) {
    return vec2(across * 0.5 + 0.5, along / (2.0 * RibbonRadius)) * texelsAcross;
}

// 1 where a pattern of texels can be made out on the screen, 0 where it is so small that it would only flicker and
// should give way to its average colour. What makes up a pattern is a few texels long, so it bears up to two a pixel.
float texel_detail(vec2 texels) {
    vec2 perPixel = fwidth(texels);
    return 1.0 - smoothstep(1.0, 2.2, max(perPixel.x, perPixel.y));
}

#endif
