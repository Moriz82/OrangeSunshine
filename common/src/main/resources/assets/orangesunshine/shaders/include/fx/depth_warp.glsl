// include/fx/depth_warp.glsl: depth parallax, depth-differential scale and block breathing (F1, need depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// depth_warp, library visual/depth_perception_distortions (F1): parallax, offset scales with (depthLinear - focus), depth-tested against the source pixel
vec2 fx_depth_warp(
    vec2 uv,
    float depthLinear,
    float amount,
    float t,
    float handMask
) {
    return uv;
}

// depth_warp, library visual/perspective_distortions (F1): uv' = c + (uv - c) / (1 + nearScale * w(depth)), w larger for near depth
vec2 fx_depth_scale(
    vec2 uv,
    float depthLinear,
    float nearScale,
    float handMask
) {
    return uv;
}

// depth_warp, library visual/object_activation (F1): radial breathing about the screen centre (crosshair), weighted by depth closeness to targetDepth
vec2 fx_object_breathe(
    vec2 uv,
    float depthLinear,
    float targetDepth,
    float amount,
    float t,
    float handMask
) {
    return uv;
}
