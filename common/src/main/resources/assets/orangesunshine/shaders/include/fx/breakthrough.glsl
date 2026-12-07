// include/fx/breakthrough.glsl: breakthrough style layers (F2, library section 4.3). Returned as rgb plus alpha, alpha 0 is no change. The wrapper mixes it over the world by 1 - WorldVis.
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// breakthrough, library visual/breakthrough (F2): tunnel geometry, white-out lattice, edge tunnel, flattened strips. world is the camera-anchored position, or vec3(0) in REDUCED
vec4 fx_breakthrough(
    vec2 uv,
    vec3 world,
    float style,
    float phase,
    float phaseT,
    float btTime,
    float bright,
    float hue,
    float edge,
    float tunnelPhase,
    float tunnelAngle,
    float aspect,
    float seed
) {
    return vec4(0.0);
}
