// include/fx/patterning.glsl: surface recolour mask from world position (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// patterning, library visual/environmental_patterning (F2): 4- or 8-fold fold of fract(worldPos.plane / size), hue rotate inside the mask, luminance kept, change per pixel clamped to 0.05
vec3 fx_patterning(
    vec3 c,
    vec3 worldPos,
    int plane,
    float variance,
    float handMask,
    float amount,
    float sizeLevel,
    float hue,
    float line,
    float morphPhase
) {
    return c;
}
