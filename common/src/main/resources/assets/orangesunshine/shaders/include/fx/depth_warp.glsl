// include/fx/depth_warp.glsl: depth parallax, depth-differential scale and block breathing (F1, need depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// The fixed depth focus of depth_perception_distortions in blocks (ruling P4-R15, I10 and I11): depth layers nearer
// than it slide one way and farther ones the other. It reads no centre depth, so no crosshair move makes it jump.
const float FX_DEPTH_FOCUS = 12.0;

// The search of fx_layer_search: steps from the nearest layer to the farthest and halvings of the step that meets one.
const int FX_LAYER_STEPS = 8;
const int FX_LAYER_REFINE = 3;
// Two neighbour sources whose nearness differs by more than this lie on different layers.
const float FX_LAYER_JUMP = 0.05;
// How far the fill of a gap runs back into the shown layer, as a share of the gap. 0 smears one pixel, 1 mirrors.
const float FX_LAYER_MIRROR = 0.3;

// The nearness of a linear depth, 1 for the layer that moves most toward the viewer. With nearScale above 0 it is the
// near weight of perspective_distortions: 1 within 2 blocks, 0 beyond 16 and on the sky. Otherwise it is the parallax
// of depth_perception_distortions: 1 at the camera, 0.5 at FX_DEPTH_FOCUS, 0 from twice that depth on.
float fx_nearness(float depthLinear, float nearScale) {
    return nearScale > 0.0 ? 1.0 - smoothstep(2.0, 16.0, depthLinear)
            : clamp(1.0 - 0.5 * depthLinear / FX_DEPTH_FOCUS, 0.0, 1.0);
}

// The source uv of a pixel when the layer of nearness n covers it: scaled about the centre and slid along `slide`.
vec2 fx_layer_source(vec2 uv, float n, float nearScale, vec2 slide) {
    return 0.5 + (uv - 0.5) / (1.0 + nearScale * n) + slide * (1.0 - 2.0 * n);
}

// The nearness of the surface at a source uv, -1 on the hand, which is no source for a world pixel (ruling P4-R21, N3).
float fx_source_nearness(vec2 src, float nearScale, sampler2D depthTex, sampler2D handTex, float farPlane) {
    if (textureLod(handTex, src, 0.0).r < 1.0) {
        return -1.0;
    }
    return fx_nearness(fx_linearize(textureLod(depthTex, src, 0.0).r, FX_NEAR_PLANE, farPlane), nearScale);
}

// depth_warp (ruling P4-R21, I6): the source of a pixel when each depth layer moves on its own. The search runs n from
// 1 to 0 and stops at the first source whose own nearness reaches n: the nearest surface that moves onto the pixel. A
// source nearness between two steps is tried as well, so the search does not step over a thin object or an outer edge.
// The halvings then narrow the step. When it ends in a jump between two layers, no surface moves onto the pixel. It
// shows the farther layer beside the gap, folded back at the jump. The callers shrink the warp toward the hand
// (fx_hand_room), so a source on the hand is an exception, and the world beside the hand stands in for it. The search
// reads at most 23 sources, each with one depth tap and one hand tap.
vec2 fx_layer_search(
    vec2 uv,
    float nearScale,
    vec2 slide,
    sampler2D depthTex,
    sampler2D handTex,
    float farPlane
) {
    float hi = 1.0;
    float atHi = fx_source_nearness(fx_layer_source(uv, 1.0, nearScale, slide), nearScale, depthTex, handTex, farPlane);
    if (atHi >= 1.0) {
        return fx_layer_source(uv, 1.0, nearScale, slide);
    }
    float lo = 0.0;
    float atLo = 0.0;
    for (int i = FX_LAYER_STEPS - 1; i >= 0; i--) {
        lo = float(i) / float(FX_LAYER_STEPS);
        if (atHi > lo) {
            float own = fx_source_nearness(fx_layer_source(uv, atHi, nearScale, slide), nearScale, depthTex, handTex,
                    farPlane);
            if (own >= atHi - 0.5 * FX_LAYER_JUMP) {
                lo = atHi;
                atLo = max(own, atHi);
                break;
            }
        }
        atLo = fx_source_nearness(fx_layer_source(uv, lo, nearScale, slide), nearScale, depthTex, handTex, farPlane);
        if (atLo >= lo) {
            break;
        }
        if (i > 0) {
            hi = lo;
            atHi = atLo;
        }
    }
    for (int i = 0; i < FX_LAYER_REFINE; i++) {
        float mid = 0.5 * (lo + hi);
        float atMid = fx_source_nearness(fx_layer_source(uv, mid, nearScale, slide), nearScale, depthTex, handTex,
                farPlane);
        if (atMid >= mid) {
            lo = mid;
            atLo = atMid;
        } else {
            hi = mid;
            atHi = atMid;
        }
    }
    if (max(atLo, atHi) < 0.0) {
        return uv;
    }
    if (min(atLo, atHi) >= 0.0 && abs(atLo - atHi) <= FX_LAYER_JUMP) {
        float gLo = atLo - lo;
        float gHi = hi - atHi;
        return fx_layer_source(uv, mix(lo, hi, gLo / max(gLo + gHi, 1e-5)), nearScale, slide);
    }
    bool farSide = atHi >= 0.0;
    float edge = farSide ? hi : lo;
    float own = farSide ? atHi : atLo;
    float back = abs(edge - own) * FX_LAYER_MIRROR;
    vec2 fill = fx_layer_source(uv, farSide ? edge + back : edge - back, nearScale, slide);
    if (farSide) {
        // The background keeps its own height beside an object and its own column above or below one, so a horizon
        // stays straight behind it. A second reading of the nearness follows a floor that comes closer.
        vec2 rest = fx_layer_source(uv, own, nearScale, slide);
        vec2 beside = vec2(fill.x, rest.y);
        float found = fx_source_nearness(beside, nearScale, depthTex, handTex, farPlane);
        if (found >= 0.0 && abs(found - own) <= 2.0 * FX_LAYER_JUMP) {
            return vec2(fill.x, fx_layer_source(uv, found, nearScale, slide).y);
        }
        vec2 over = vec2(rest.x, fill.y);
        found = fx_source_nearness(over, nearScale, depthTex, handTex, farPlane);
        if (found >= 0.0 && abs(found - own) <= 2.0 * FX_LAYER_JUMP) {
            return vec2(fx_layer_source(uv, found, nearScale, slide).x, fill.y);
        }
    }
    float there = fx_source_nearness(fill, nearScale, depthTex, handTex, farPlane);
    if (there < 0.0 || abs(there - own) > 2.0 * FX_LAYER_JUMP) {
        fill = fx_layer_source(uv, edge, nearScale, slide);
    }
    return fill;
}

// depth_warp, library visual/depth_perception_distortions (F1): parallax. The layer at the focus rests, nearer layers
// slide one way and farther ones (the sky with them) the other, by up to amount (h, mostly horizontal), with period
// 16 s. The slide shrinks to 0 at the frame border over twice its length, so no mirrored fold shows there.
// handMask is 1 on hand pixels, which stay.
vec2 fx_depth_warp(
    vec2 uv,
    float amount,
    float aspect,
    float t,
    sampler2D depthTex,
    sampler2D handTex,
    float farPlane,
    float handMask
) {
    if (amount <= 0.0 || handMask > 0.5) {
        return uv;
    }
    vec2 slide = vec2(1.0 / aspect, 0.1) * amount * sin(t * (FX_TAU / 16.0));
    slide *= min(vec2(1.0), min(uv, 1.0 - uv) / max(2.0 * abs(slide), 1e-6));
    return fx_layer_search(uv, 0.0, slide, depthTex, handTex, farPlane);
}

// depth_warp, library visual/perspective_distortions (F1): uv' = c + (uv - c) / (1 + nearScale * w(depth)), w larger for
// near depth, so a near object grows over its background and over the sky (I7). handMask is 1 on hand pixels, which stay.
vec2 fx_depth_scale(
    vec2 uv,
    float nearScale,
    sampler2D depthTex,
    sampler2D handTex,
    float farPlane,
    float handMask
) {
    if (nearScale <= 0.0 || handMask > 0.5) {
        return uv;
    }
    return fx_layer_search(uv, nearScale, vec2(0.0), depthTex, handTex, farPlane);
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
