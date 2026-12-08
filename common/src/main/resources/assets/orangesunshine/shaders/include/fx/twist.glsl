// include/fx/twist.glsl: twist and the breakthrough warps stretch, recede, pull and split (F1, no depth).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// The breakthrough warps (stretch, recede, pull, split) stay identities until Plan 4 Task 15b.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// twist, library visual/visual_twisting (F1): swirl about the screen centre, angle = amount * (1 - smoothstep(0, radius, r)), period 16 s.
// amount in radians at the centre, radius in h. The swirl swings between -amount and amount (1/16 Hz).
vec2 fx_twist(
    vec2 uv,
    float aspect,
    float t,
    float amount,
    float radius
) {
    if (amount == 0.0 || radius <= 0.0) {
        return uv;
    }
    vec2 d = (uv - 0.5) * vec2(aspect, 1.0);
    float angle = amount * (1.0 - smoothstep(0.0, radius, length(d))) * sin(t * (FX_TAU / 16.0));
    float ca = cos(angle);
    float sa = sin(angle);
    d = vec2(ca * d.x - sa * d.y, sa * d.x + ca * d.y);
    return d * vec2(1.0 / aspect, 1.0) + 0.5;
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
