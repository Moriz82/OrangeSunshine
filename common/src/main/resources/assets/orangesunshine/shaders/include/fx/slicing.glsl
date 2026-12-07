// include/fx/slicing.glsl: scenery slicing, the F3 form and the reduced offset form.
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// slicing, library visual/scenery_slicing (F3): per angled band a hash picks the current frame or History (held for sliceStep), small spatial offset, thin rainbow fringe on some cut edges
vec3 fx_slicing(
    vec3 c,
    vec2 uv,
    sampler2D historyTex,
    float aspect,
    float t,
    float amount,
    float count,
    float angle,
    float offset,
    float delayed,
    float sliceStep,
    float fringe,
    float seed
) {
    return c;
}

// slicing, library visual/scenery_slicing (REDUCED): the offset-only form, no History
vec2 fx_slicing_offset(
    vec2 uv,
    float aspect,
    float t,
    float amount,
    float count,
    float angle,
    float offset,
    float sliceStep,
    float seed
) {
    return uv;
}
