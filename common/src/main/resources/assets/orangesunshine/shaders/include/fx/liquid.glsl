// include/fx/liquid.glsl: texture liquidation (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// liquid, library visual/texture_liquidation (F2): mix toward the L-chain blur where the local luminance gradient is low, slow world-anchored drift of the blur sample
vec3 fx_liquid(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    sampler2D blurTex,
    vec3 worldPos,
    float useDepth,
    vec2 invSize,
    float amount,
    float edgeKeep,
    float t
) {
    return c;
}
