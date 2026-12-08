// include/fx/lens.glsl: barrel and pincushion lens warp and zoom (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// lens, library visual/perspective_distortions and visual/field_of_view_alteration (F1): lens warp (positive barrel, negative pincushion) and a uv zoom about the centre.
// The radius is aspect corrected and 1 at the frame corner, so lensWarp is the stretch at the corner. zoom 0 is off,
// zoom z shows 1 / (1 + z) of the frame.
vec2 fx_lens(
    vec2 uv,
    float aspect,
    float lensWarp,
    float zoom
) {
    if (lensWarp == 0.0 && zoom == 0.0) {
        return uv;
    }
    vec2 d = (uv - 0.5) * vec2(aspect, 1.0);
    float r2 = dot(d, d) / (0.25 * (aspect * aspect + 1.0));
    d *= (1.0 - lensWarp * r2) / (1.0 + zoom);
    return d * vec2(1.0 / aspect, 1.0) + 0.5;
}
