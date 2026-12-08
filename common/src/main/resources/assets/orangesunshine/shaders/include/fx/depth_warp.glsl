// include/fx/depth_warp.glsl: depth parallax, depth-differential scale and block breathing (F1, need depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// depth_warp, library visual/depth_perception_distortions (F1): parallax, offset scales with (depthLinear - focus), depth-tested against the source pixel.
// focus is the linear depth at the crosshair. The offset (amount in h, mostly horizontal) swings with period 16 s.
// A sample farther than the pixel by more than 1 block is rejected, so far pixels never smear over near edges.
vec2 fx_depth_warp(
    vec2 uv,
    float depthLinear,
    float focus,
    float amount,
    float aspect,
    float t,
    sampler2D depthTex,
    float farPlane,
    float keepMask
) {
    if (amount <= 0.0 || keepMask > 0.5) {
        return uv;
    }
    float k = clamp((depthLinear - focus) / max(focus, 1.0), -1.0, 1.0);
    vec2 src = uv + vec2(1.0 / aspect, 0.3) * amount * k * sin(t * (FX_TAU / 16.0));
    float srcDepth = fx_linearize(texture(depthTex, src).r, FX_NEAR_PLANE, farPlane);
    return srcDepth > depthLinear + 1.0 ? uv : src;
}

// depth_warp, library visual/perspective_distortions (F1): uv' = c + (uv - c) / (1 + nearScale * w(depth)), w larger for near depth.
// w is 1 within 2 blocks and 0 beyond 16, read at the scaled source, so a near object grows over its background.
vec2 fx_depth_scale(
    vec2 uv,
    float nearScale,
    sampler2D depthTex,
    float farPlane,
    float keepMask
) {
    if (nearScale <= 0.0 || keepMask > 0.5) {
        return uv;
    }
    vec2 src = 0.5 + (uv - 0.5) / (1.0 + nearScale);
    float w = 1.0 - smoothstep(2.0, 16.0, fx_linearize(texture(depthTex, src).r, FX_NEAR_PLANE, farPlane));
    return 0.5 + (uv - 0.5) / (1.0 + nearScale * w);
}

// depth_warp, library visual/object_activation (F1): radial breathing about the screen centre (crosshair), weighted by depth closeness to targetDepth.
// amount is the scale amplitude (0.06 is 6 percent), period 4 s (1/4 Hz). Pixels within 15 percent of the target depth
// breathe fully, beyond 40 percent not at all, so the background stays still.
vec2 fx_object_breathe(
    vec2 uv,
    float depthLinear,
    float targetDepth,
    float amount,
    float t,
    float keepMask
) {
    if (amount <= 0.0 || keepMask > 0.5) {
        return uv;
    }
    float close = 1.0 - smoothstep(0.15, 0.4, abs(depthLinear - targetDepth) / max(targetDepth, 0.5));
    float scale = 1.0 + amount * close * sin(t * (FX_TAU / 4.0));
    return 0.5 + (uv - 0.5) / scale;
}
