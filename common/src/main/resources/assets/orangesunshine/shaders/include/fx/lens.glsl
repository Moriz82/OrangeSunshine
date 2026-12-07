// include/fx/lens.glsl: barrel and pincushion lens warp and zoom (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// lens, library visual/perspective_distortions and visual/field_of_view_alteration (F1): lens warp (positive barrel, negative pincushion) and a uv zoom about the centre
vec2 fx_lens(
    vec2 uv,
    float aspect,
    float lensWarp,
    float zoom
) {
    return uv;
}
