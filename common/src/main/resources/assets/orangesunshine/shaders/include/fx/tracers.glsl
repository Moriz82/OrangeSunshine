// include/fx/tracers.glsl: tracers and frame hold (F3).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// tracers, library visual/tracers and visual/frame_rate_suppression (F3): blend History into c with the half-life weight, hue-shifted trail, cross-fade by holdMix, ordered dither from fragCoord
vec3 fx_tracers(
    vec3 c,
    vec2 uv,
    sampler2D historyTex,
    vec2 fragCoord,
    float weight,
    float hue,
    float holdMix,
    float ditherSeed
) {
    return c;
}
