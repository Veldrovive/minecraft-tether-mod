#ifndef TETHERLINE_FRAME_GLSL
#define TETHERLINE_FRAME_GLSL

// Written once per frame by FrameUniforms.
layout(std140) uniform TetherFrame {
    mat4 ViewMat;
    vec3 RibbonColor;
    float RibbonRadius;
    float WavePhase;
    float WaveSpacing;
    float WaveDepth;
};

#endif
