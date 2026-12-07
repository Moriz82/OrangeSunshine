// include/fx/after.glsl: after-images: the L4 buffer update and the F2 ghost mix.
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// after, library visual/after_images L4 os_after: inject cur (motion-weighted) and bright, decay the buffer. prev is the previous AfterSampler texel, the result is the new texel
vec4 fx_after_update(
    vec4 prev,
    vec3 cur,
    vec3 bright,
    float decay,
    float inject,
    float motion
) {
    return prev;
}

// after, library visual/after_images (F2): positive ghost from the buffer, minus a complementary fringe along its 4-tap luminance gradient
vec3 fx_after(
    vec3 c,
    vec2 uv,
    sampler2D afterTex,
    vec2 invSize,
    float strength,
    float edge
) {
    return c;
}
