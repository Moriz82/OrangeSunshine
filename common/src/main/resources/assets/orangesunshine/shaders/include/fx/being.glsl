// include/fx/being.glsl: procedural being for the breakthrough sequences (F2, library section 4.3). Returned as rgb plus alpha, alpha 0 is no change.
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// being, library visual/breakthrough (F2): the procedural being drawn in the style set by `style`, faded by alpha (BeingAlpha)
vec4 fx_being(
    vec2 uv,
    float aspect,
    float btTime,
    float alpha,
    float style,
    float seed
) {
    return vec4(0.0);
}
