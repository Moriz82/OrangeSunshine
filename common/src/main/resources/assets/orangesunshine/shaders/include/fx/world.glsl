// include/fx/world.glsl: depth to world position, plane pick, reprojection and periodic noise (library section 4.2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks. World positions are camera-relative plus CameraPosFrac, in blocks.
// The depth buffer is standard (not reversed): a depth value is ndc.z * 0.5 + 0.5 (Plan 4 Task 7).

// The world wrap of CameraPosFrac in blocks (library section 1, WorldLattice.WORLD_WRAP).
const float FX_WORLD_WRAP = 60.0;

// world, library 4.2 worldPos: NDC from uv and DepthSnap times InvViewProj, plus CameraPosFrac, so the result stays small enough for float noise (F1, F2)
vec3 fx_world_pos(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec3 camFrac
) {
    float depth = texture(depthTex, uv).r;
    vec4 p = invViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w + camFrac;
}

// world, library 4.2 planeOf: normal from screen-space derivatives of the world position (two extra depth taps) snapped to an axis, 0 = xz, 1 = xy, 2 = zy
int fx_plane_of(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec3 camFrac,
    vec2 invSize
) {
    vec3 p = fx_world_pos(uv, depthTex, invViewProj, camFrac);
    vec3 px = fx_world_pos(uv + vec2(invSize.x, 0.0), depthTex, invViewProj, camFrac);
    vec3 py = fx_world_pos(uv + vec2(0.0, invSize.y), depthTex, invViewProj, camFrac);
    vec3 n = abs(cross(px - p, py - p));
    if (n.y >= n.x && n.y >= n.z) {
        return 0;
    }
    return n.z >= n.x ? 1 : 2;
}

// world, library 4.1 distance rule (ruling P4-R15, I3): the pixel footprint in blocks per pixel at uv, the larger of
// the x and y steps to a neighbour pixel on the surface. Each step takes the nearer of the two neighbours, so a depth
// edge beside the pixel does not count, and floors seen at a grazing angle count their foreshortening.
float fx_footprint(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec3 camFrac,
    vec2 invSize
) {
    vec3 p = fx_world_pos(uv, depthTex, invViewProj, camFrac);
    float sx = min(length(fx_world_pos(uv + vec2(invSize.x, 0.0), depthTex, invViewProj, camFrac) - p),
            length(fx_world_pos(uv - vec2(invSize.x, 0.0), depthTex, invViewProj, camFrac) - p));
    float sy = min(length(fx_world_pos(uv + vec2(0.0, invSize.y), depthTex, invViewProj, camFrac) - p),
            length(fx_world_pos(uv - vec2(0.0, invSize.y), depthTex, invViewProj, camFrac) - p));
    return max(sx, sy);
}

// world, ruling P4-R15 (I1, I3): how much of a world-anchored offset `off` (uv) a pixel may take, 1, 0.5 or 0. A source
// on the hand, on the sky or on another surface is refused, and the half offset is tried before none, so the offset
// fades out toward an edge instead of pulling sky into the ground, the hand into the world or a block over its
// background. A source is on the same surface when its depth differs from depthLinear by at most 0.25 blocks plus
// 1.5 times the distance the offset spans on the surface (footprint in blocks per pixel times the offset in pixels).
float fx_accept_offset(
    vec2 uv,
    vec2 off,
    float depthLinear,
    float footprint,
    vec2 invSize,
    sampler2D depthTex,
    sampler2D handTex,
    float farPlane
) {
    float span = footprint * length(off / invSize);
    for (int i = 0; i < 2; i++) {
        float s = i == 0 ? 1.0 : 0.5;
        vec2 src = fx_mirror_uv(uv + off * s);
        float d = textureLod(depthTex, src, 0.0).r;
        if (textureLod(handTex, src, 0.0).r >= 1.0 && d < 1.0
                && abs(fx_linearize(d, FX_NEAR_PLANE, farPlane) - depthLinear) <= 0.25 + 1.5 * span * s) {
            return s;
        }
    }
    return 0.0;
}

// world, library 4.2 reproject: the screen UV of a camera-relative world point (ViewProj times the point)
vec2 fx_reproject(
    vec3 camRelPos,
    mat4 viewProj
) {
    vec4 clip = viewProj * vec4(camRelPos, 1.0);
    if (clip.w <= 1e-4) {
        // Behind the camera: off screen.
        return vec2(-1.0);
    }
    return clip.xy / clip.w * 0.5 + 0.5;
}

// The hash of an integer lattice point wrapped to `cells` cells, 0 to 1.
float fx_lattice_hash(vec3 cell, float cells, float seed) {
    vec3 c = mod(cell, cells);
    return fract(sin(dot(c, vec3(127.1, 311.7, 74.7)) + seed * 0.013) * 43758.5453);
}

// world, library 4.2 periodic noise: value noise of p (blocks) with `cells` cells over the 60 block wrap, so the CameraPosFrac wrap shows no seam; 0 to 1
float fx_noise_periodic(
    vec3 p,
    float cells,
    float seed
) {
    vec3 q = p * (cells / FX_WORLD_WRAP);
    vec3 i = floor(q);
    vec3 f = q - i;
    vec3 u = f * f * (3.0 - 2.0 * f);
    float a = fx_lattice_hash(i, cells, seed);
    float b = fx_lattice_hash(i + vec3(1.0, 0.0, 0.0), cells, seed);
    float c = fx_lattice_hash(i + vec3(0.0, 1.0, 0.0), cells, seed);
    float d = fx_lattice_hash(i + vec3(1.0, 1.0, 0.0), cells, seed);
    float e = fx_lattice_hash(i + vec3(0.0, 0.0, 1.0), cells, seed);
    float g = fx_lattice_hash(i + vec3(1.0, 0.0, 1.0), cells, seed);
    float h = fx_lattice_hash(i + vec3(0.0, 1.0, 1.0), cells, seed);
    float k = fx_lattice_hash(i + vec3(1.0, 1.0, 1.0), cells, seed);
    return mix(mix(mix(a, b, u.x), mix(c, d, u.x), u.y), mix(mix(e, g, u.x), mix(h, k, u.x), u.y), u.z);
}

// world, library 4.2: 1 on hand pixels (HandDepthSampler below 1), 0 elsewhere
float fx_hand_mask(
    float handDepth
) {
    return handDepth < 1.0 ? 1.0 : 0.0;
}

// world, library 4.2: 1 on sky pixels (depth 1 in DepthSnap), 0 elsewhere
float fx_sky_mask(
    float depth
) {
    return depth >= 1.0 ? 1.0 : 0.0;
}
