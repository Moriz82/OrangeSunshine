// include/fx/cells.glsl: card cubism and hex orbism, two separate grids (F1).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive in h (the body scales x by 1 / aspect).

// cells: a hash of a grid cell, 0 to 1
float fx_cell_hash(vec2 cell, float seed) {
    return fract(sin(dot(cell, vec2(12.9898, 78.233)) + seed * 0.37) * 43758.5453);
}

// cells, library visual/environmental_cubism (F1): irregular card grid (rows offset by a hash, cards 1.4 times as wide
// as high), per-card affine about the card centre (rotation, anisotropic scale for a fake tilt, offset) that wobbles
// with a per-card phase and settles back. Returns (uv of the source, gap mask, brightness factor). A source within
// the gap of its card edge, or outside its card, is a dark gap: the wrapper multiplies it by 0.1 (never pure black).
// Lengths in h, rot in radians, wobblePhase in cycles.
vec4 fx_cubism(
    vec2 uv,
    float aspect,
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
    if (amount <= 0.0 || size <= 0.0) {
        return vec4(uv, 0.0, 1.0);
    }
    vec2 p = vec2(uv.x * aspect, uv.y);
    vec2 card = vec2(size * 1.4, size);
    float row = floor(p.y / card.y);
    float rowShift = fx_cell_hash(vec2(row, 7.0), seed) * card.x;
    float col = floor((p.x + rowShift) / card.x);
    vec2 cell = vec2(col, row);
    vec2 centre = vec2((col + 0.5) * card.x - rowShift, (row + 0.5) * card.y);
    float h1 = fx_cell_hash(cell, seed + 1.0) * 2.0 - 1.0;
    float h2 = fx_cell_hash(cell, seed + 2.0) * 2.0 - 1.0;
    float h3 = fx_cell_hash(cell, seed + 3.0) * 2.0 - 1.0;
    float h4 = fx_cell_hash(cell, seed + 4.0) * 2.0 - 1.0;
    float h5 = fx_cell_hash(cell, seed + 5.0) * 2.0 - 1.0;
    float wob = sin((wobblePhase + fx_cell_hash(cell, seed + 6.0)) * FX_TAU) * amount;
    float a = rot * h1 * wob;
    vec2 scale = vec2(1.0 + tilt * h2 * wob, 1.0 - tilt * h2 * wob);
    vec2 d = p - centre - vec2(h3, h4) * offset * wob;
    float ca = cos(a);
    float sa = sin(a);
    d = vec2(ca * d.x + sa * d.y, -sa * d.x + ca * d.y) / scale;
    // Each card insets by half the gap at full wobble, so two cards are at most `gap` apart and close at rest
    // (ruling P4-R15, I5).
    vec2 halfCard = card * 0.5 - 0.5 * gap * abs(wob);
    float inside = step(abs(d.x), halfCard.x) * step(abs(d.y), halfCard.y);
    vec2 src = centre + d;
    return vec4(src.x / aspect, src.y, (1.0 - inside) * amount, 1.0 + shade * h5 * wob);
}

// cells, library visual/environmental_orbism (F1): hexagonal grid of round lenses (cell size in h), a spherical
// refraction bulge per cell (amount is the refraction as a fraction of a cell) and a rim shade. The grid drifts along x
// by `offset` (h, one cell per clock period). Returns (uv of the source, rim brightness factor).
vec3 fx_orbism(
    vec2 uv,
    float aspect,
    float amount,
    float size,
    float rim,
    float offset,
    float seed
) {
    if (amount <= 0.0 || size <= 0.0) {
        return vec3(uv, 1.0);
    }
    vec2 p = vec2(uv.x * aspect + offset, uv.y);
    vec2 r = vec2(1.0, 1.7320508) * size;
    vec2 h = r * 0.5;
    vec2 a = mod(p, r) - h;
    vec2 b = mod(p - h, r) - h;
    vec2 d = dot(a, a) < dot(b, b) ? a : b;
    float q = clamp(length(d) / (size * 0.5), 0.0, 1.0);
    vec2 src = p - d * amount * (1.0 - q * q);
    return vec3((src.x - offset) / aspect, src.y, 1.0 - rim * smoothstep(0.6, 1.0, q));
}
