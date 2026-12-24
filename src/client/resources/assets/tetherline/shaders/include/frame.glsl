#ifndef TETHERLINE_FRAME_GLSL
#define TETHERLINE_FRAME_GLSL

// Written once per frame by FrameUniforms.
layout(std140) uniform TetherFrame {
    mat4 ViewMat;
    vec3 RibbonColor;
    float RibbonRadius;
    // Of the animation in force: a line either dims or wiggles, and the strength of the other is 0.
    float WavePhase;
    float WaveSpacing;
    float WaveDepth;
    // In blocks, up and as much down, in the middle of a long link.
    float WiggleHeight;
    // Of one wave, in links.
    float WiggleLength;
};

#endif
