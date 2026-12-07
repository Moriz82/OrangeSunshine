// include/fx/cells.glsl: card cubism and hex orbism, two separate grids (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// cells, library visual/environmental_cubism (F1): irregular card grid, per-card affine, dark gap (multiply by 0.1) outside the card
vec3 fx_cubism(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float t,
    float amount,
    float size,
    float rot,
    float tilt,
    float offset,
    float gap,
    float shade,
    float wobblePhase,
    float seed
) {
    return c;
}

// cells, library visual/environmental_orbism (F1): hexagonal grid, spherical refraction bulge and rim shade per cell, slow drift by `offset`
vec3 fx_orbism(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float amount,
    float size,
    float rim,
    float offset,
    float seed
) {
    return c;
}
