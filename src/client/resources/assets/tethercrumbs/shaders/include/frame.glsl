#ifndef TETHERCRUMBS_FRAME_GLSL
#define TETHERCRUMBS_FRAME_GLSL

// Written once per frame by FrameUniforms.
layout(std140) uniform TetherFrame {
    mat4 ViewMat;
    vec3 RibbonColor;
    float RibbonRadius;
    // Of the bands of dimming. The depth is 0 while there are none.
    float WavePhase;
    float WaveSpacing;
    float WaveDepth;
    float WigglePhase;
    // In blocks, up and as much down, in the middle of a long link. 0 while the lines do not wiggle.
    float WiggleHeight;
    // Of one wave, in links.
    float WiggleLength;
};

#endif
