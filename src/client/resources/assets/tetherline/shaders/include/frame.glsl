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
    float WiggleHeight;
};

#endif
