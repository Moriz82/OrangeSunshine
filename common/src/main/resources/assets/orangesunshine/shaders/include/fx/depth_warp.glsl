// include/fx/depth_warp.glsl: depth parallax, depth-differential scale and block breathing (F1, need depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// The fixed depth focus of depth_perception_distortions in blocks (ruling P4-R15, I10 and I11): depth layers nearer
// than it slide one way and farther ones the other. It reads no centre depth, so no crosshair move makes it jump.
const float FX_DEPTH_FOCUS = 12.0;

// The parallax factor of depth_perception_distortions at a linear depth: -1 at the camera, 0 at the focus, 1 at twice it.
float fx_depth_parallax(float depthLinear, float focus) {
    return clamp((depthLinear - focus) / max(focus, 1.0), -1.0, 1.0);
}

// depth_warp, library visual/depth_perception_distortions (F1): parallax, the offset scales with (depth - focus).
// The offset (amount in h, mostly horizontal) swings with period 16 s. The pixel shows the source whose own parallax
// moves it here: two fixed-point steps from the pixel's own depth, and the pixel keeps its colour when they disagree,
// so a layer never shows a second copy of another layer. A source farther than the pixel by more than 1 block is
// refused, so far pixels never smear over near edges. keepMask is 1 on hand and sky pixels.
vec2 fx_depth_warp(
    vec2 uv,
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
    vec2 dir = vec2(1.0 / aspect, 0.3) * amount * sin(t * (FX_TAU / 16.0));
    float depthLinear = fx_linearize(texture(depthTex, uv).r, FX_NEAR_PLANE, farPlane);
    float k = fx_depth_parallax(depthLinear, focus);
    for (int i = 0; i < 2; i++) {
        vec2 src = uv + dir * k;
        float srcDepth = fx_linearize(texture(depthTex, fx_mirror_uv(src)).r, FX_NEAR_PLANE, farPlane);
        float ks = fx_depth_parallax(srcDepth, focus);
        if (abs(ks - k) * length(dir / vec2(1.0 / aspect, 1.0)) < 0.002) {
            return srcDepth > depthLinear + 1.0 ? uv : src;
        }
        k = ks;
    }
    return uv;
}

// The near-scale weight of perspective_distortions at a uv: 1 within 2 blocks, 0 beyond 16 and on the sky.
float fx_near_weight(vec2 uv, sampler2D depthTex, float farPlane) {
    return 1.0 - smoothstep(2.0, 16.0, fx_linearize(texture(depthTex, uv).r, FX_NEAR_PLANE, farPlane));
}

// depth_warp, library visual/perspective_distortions (F1): uv' = c + (uv - c) / (1 + nearScale * w(depth)), w larger for
// near depth. The pixel shows the nearest source whose own weight scales it here (ruling P4-R15, I6): up to 4
// fixed-point steps start from w = 1, so a near object grows over its background and over the sky (I7). When the
// steps do not agree, the pixel is a disocclusion and shows the farthest source tried (the background beside the
// object), so no object part appears twice. handMask is 1 on hand pixels, which stay.
vec2 fx_depth_scale(
    vec2 uv,
    float nearScale,
    sampler2D depthTex,
    float farPlane,
    float handMask
) {
    if (nearScale <= 0.0 || handMask > 0.5) {
        return uv;
    }
    float w = 1.0;
    vec2 src = uv;
    vec2 fill = uv;
    float fillW = 2.0;
    float delta = 1.0;
    for (int i = 0; i < 4; i++) {
        src = 0.5 + (uv - 0.5) / (1.0 + nearScale * w);
        float ws = fx_near_weight(src, depthTex, farPlane);
        delta = abs(ws - w);
        if (delta * nearScale < 0.004) {
            return src;
        }
        if (ws < fillW) {
            fillW = ws;
            fill = src;
        }
        w = ws;
    }
    // A smooth surface (a floor) still converging keeps its last step. A jump between layers is a disocclusion.
    return delta < 0.1 ? src : fill;
}

// depth_warp, library visual/object_activation (F1): radial breathing about the screen centre (crosshair), weighted by
// depth closeness to target (blocks, the eased crosshair distance from the CPU, ruling P4-R15 3). amount is the scale
// amplitude (0.06 is 6 percent), period 4 s (1/4 Hz). Pixels within 15 percent of the target depth breathe fully,
// beyond 40 percent not at all, so the background stays still. The weight is the larger of the pixel's own and its
// full-scale source's (I9), so the object swells over its background and also shrinks inside its outline.
// handMask is 1 on hand pixels, which stay.
vec2 fx_object_breathe(
    vec2 uv,
    float target,
    float amount,
    float t,
    sampler2D depthTex,
    float farPlane,
    float handMask
) {
    if (amount <= 0.0 || handMask > 0.5) {
        return uv;
    }
    float s = amount * sin(t * (FX_TAU / 4.0));
    vec2 full = 0.5 + (uv - 0.5) / (1.0 + s);
    float tol = max(target, 0.5);
    float here = fx_linearize(texture(depthTex, uv).r, FX_NEAR_PLANE, farPlane);
    float there = fx_linearize(texture(depthTex, full).r, FX_NEAR_PLANE, farPlane);
    float close = max(1.0 - smoothstep(0.15, 0.4, abs(here - target) / tol),
            1.0 - smoothstep(0.15, 0.4, abs(there - target) / tol));
    return 0.5 + (uv - 0.5) / (1.0 + s * close);
}
