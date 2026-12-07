// include/fx/geometry.glsl: procedural geometry overlay and its tunnel mode (F2). The overlay is returned as rgb plus alpha, alpha 0 is no change.
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// geometry, library visual/geometry (F2): lattice, fractal, organic or mechanical overlay. Levels 1 to 4 weight toward dark and flat areas (variance, luma), level 5 and up is depth-locked
vec4 fx_geometry(
    vec2 uv,
    float aspect,
    vec3 worldPos,
    float useDepth,
    float variance,
    float luma,
    float level,
    float alpha,
    float style,
    float phase,
    float cell,
    float angle,
    float huePhase,
    float whiteOut,
    float seed
) {
    return vec4(0.0);
}

// geometry, library section 4.3 (F2): tunnel mode of the same generator for the breakthrough sequences
vec4 fx_geometry_tunnel(
    vec2 uv,
    float aspect,
    float style,
    float tunnelPhase,
    float tunnelAngle,
    float btTime,
    float btHue,
    float btEdge,
    float seed
) {
    return vec4(0.0);
}
