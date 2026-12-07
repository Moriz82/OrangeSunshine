// include/fx/twist.glsl: twist and the breakthrough warps stretch, recede, pull and split (F1, no depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// twist, library visual/visual_twisting (F1): swirl about the screen centre, angle = amount * (1 - smoothstep(0, radius, r)), period 16 s
vec2 fx_twist(
    vec2 uv,
    float aspect,
    float t,
    float amount,
    float radius
) {
    return uv;
}

// twist, library visual/breakthrough (F1): stretch along `angle`
vec2 fx_stretch(
    vec2 uv,
    float aspect,
    float amount,
    float angle
) {
    return uv;
}

// twist, library visual/breakthrough (F1): recede, uv scale about the centre (RecedeScale 1 is off)
vec2 fx_recede(
    vec2 uv,
    float scale
) {
    return uv;
}

// twist, library visual/breakthrough (F1): pull toward `angle`
vec2 fx_pull(
    vec2 uv,
    float aspect,
    float amount,
    float angle
) {
    return uv;
}

// twist, library visual/breakthrough (F1): split into two halves along `angle`
vec2 fx_split(
    vec2 uv,
    float aspect,
    float amount,
    float angle
) {
    return uv;
}
