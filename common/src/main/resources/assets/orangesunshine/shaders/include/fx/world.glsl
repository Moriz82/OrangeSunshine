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

// 1 / linear depth at uv, linear in the pixel position over a plane, near 0 on the sky.
float fx_inverse_depth(vec2 uv, sampler2D depthTex, float farPlane) {
    float d = textureLod(depthTex, uv, 0.0).r;
    return d < 1.0 ? 1.0 / fx_linearize(d, FX_NEAR_PLANE, farPlane) : 1e-6;
}

// The surface step from the point at homogeneous position h (InvViewProj times NDC, w is 1 / linear depth) to the
// neighbour pixel at `side` pixels: x is the distance in blocks, y the change of 1 / depth per pixel along the axis.
vec2 fx_surface_step(vec2 uv, vec2 side, vec4 h, sampler2D depthTex, mat4 invViewProj, vec2 invSize) {
    vec2 at = uv + side * invSize;
    vec4 n = invViewProj * vec4(at * 2.0 - 1.0, textureLod(depthTex, at, 0.0).r * 2.0 - 1.0, 1.0);
    return vec2(length(n.xyz / n.w - h.xyz / h.w), (n.w - h.w) * (side.x + side.y));
}

// The surface under a block outline (fx_on_outline) at uv, where 1 / depth is q: x and y are the slope of 1 / depth per
// pixel to the right and up, z is 1 / depth, or 0 where uv is on no outline. An outline is at most 7 pixels wide and lies
// less than 1 percent in front of a surface that shows on both sides of it, so the pixels
// 4 and 7 away on both sides are on one straight line. 4 depth taps, 6 more on an outline.
vec3 fx_under_outline(vec2 uv, float q, sampler2D depthTex, vec2 invSize, float farPlane) {
    for (int i = 0; i < 2; i++) {
        vec2 side = i == 0 ? vec2(invSize.x, 0.0) : vec2(0.0, invSize.y);
        vec2 along = invSize - side;
        float a = fx_inverse_depth(uv - 4.0 * side, depthTex, farPlane);
        float b = fx_inverse_depth(uv + 4.0 * side, depthTex, farPlane);
        float slope = (b - a) * 0.125;
        float gap = q - 0.5 * (a + b);
        if (gap > 3e-4 && gap < 0.01 * q
                && abs(a - 3.0 * slope - fx_inverse_depth(uv - 7.0 * side, depthTex, farPlane)) <= 1e-4
                && abs(b + 3.0 * slope - fx_inverse_depth(uv + 7.0 * side, depthTex, farPlane)) <= 1e-4) {
            float other = (fx_inverse_depth(uv + 4.0 * side + 2.0 * along, depthTex, farPlane)
                    - fx_inverse_depth(uv + 4.0 * side - 2.0 * along, depthTex, farPlane)) * 0.25;
            return vec3(i == 0 ? vec2(slope, other) : vec2(other, slope), 0.5 * (a + b));
        }
    }
    return vec3(0.0);
}

// The surface step along one axis (fx_surface_step), from the steps to the next and the last pixel: the one to the nearer
// pixel. Beside a block outline that pixel may be on the line, less than 1 percent in front of the surface. The step that
// the second pixel on its side repeats is then the one on the surface. 2 more depth taps there.
vec2 fx_axis_step(vec2 uv, vec2 side, vec2 next, vec2 last, float q, sampler2D depthTex, float farPlane) {
    if (next.y - last.y > 1e-4 && max(abs(next.y), abs(last.y)) < 0.01 * q) {
        float n = abs(fx_inverse_depth(uv + 2.0 * side, depthTex, farPlane) - q - 2.0 * next.y);
        float l = abs(fx_inverse_depth(uv - 2.0 * side, depthTex, farPlane) - q + 2.0 * last.y);
        if (abs(n - l) > 1e-4) {
            return n < l ? next : last;
        }
    }
    return next.x < last.x ? next : last;
}

// world, library 4.1 distance rule (ruling P4-R15, I3): x is the pixel footprint in blocks per pixel at uv, the larger
// of the x and y steps to a neighbour pixel on the surface. Each step takes the nearer of the two neighbours, so a depth
// edge beside the pixel does not count, and floors seen at a grazing angle count their foreshortening. y and z are the
// change of 1 / depth per pixel to the right and up, which is constant over a plane. w is 1 / depth. On a block outline
// all four are those of the surface under it.
vec4 fx_footprint(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec2 invSize,
    float farPlane
) {
    vec4 h = invViewProj * vec4(uv * 2.0 - 1.0, textureLod(depthTex, uv, 0.0).r * 2.0 - 1.0, 1.0);
    vec2 r = fx_surface_step(uv, vec2(1.0, 0.0), h, depthTex, invViewProj, invSize);
    vec2 l = fx_surface_step(uv, vec2(-1.0, 0.0), h, depthTex, invViewProj, invSize);
    vec2 u = fx_surface_step(uv, vec2(0.0, 1.0), h, depthTex, invViewProj, invSize);
    vec2 d = fx_surface_step(uv, vec2(0.0, -1.0), h, depthTex, invViewProj, invSize);
    vec3 under = fx_under_outline(uv, h.w, depthTex, invSize, farPlane);
    if (under.z > 0.0) {
        // h.xyz is the direction of the pixel and does not depend on the depth.
        vec3 p = h.xyz / under.z;
        vec3 right = (h.xyz + 2.0 * invSize.x * invViewProj[0].xyz) / (under.z + under.x);
        vec3 up = (h.xyz + 2.0 * invSize.y * invViewProj[1].xyz) / (under.z + under.y);
        return vec4(max(length(right - p), length(up - p)), under);
    }
    vec2 sx = fx_axis_step(uv, vec2(invSize.x, 0.0), r, l, h.w, depthTex, farPlane);
    vec2 sy = fx_axis_step(uv, vec2(0.0, invSize.y), u, d, h.w, depthTex, farPlane);
    return vec4(max(sx.x, sy.x), sx.y, sy.y, h.w);
}

// The march of fx_fade_offset: steps to 3 times the offset, halvings of a step that may hold an edge, and the most taps.
const int FX_FADE_STEPS = 8;
const int FX_FADE_REFINE = 3;
const int FX_FADE_TAPS = 16;

// True where the depth falls back from 1 / insideQ to 1 / q by no more than ground seen from a low eye does over `run`
// pixels: the surface folds away, and no other layer begins.
bool fx_is_fold(float q, float insideQ, vec2 run, vec2 invSize) {
    return 1.0 / q - 1.0 / insideQ <= 0.1 + invSize.y / (insideQ * insideQ) * max(length(run), 1.0);
}

// world, ruling P4-R25 (B1): true when the tap `run` pixels from the last clean one, `dev` off the plane, met the vanilla
// block outline, which is drawn 1/256 nearer to the camera than its block and belongs to it. Such a line is thin: 4 pixels
// further along the march (ahead) the surface goes on or folds away, or it does so 4 pixels to both sides of the tap. A
// march that starts on a line at a fold finds its surface at a constant distance behind the line. The foot of another
// object passes no test.
bool fx_on_outline(float dev, float insideQ, vec2 slope, vec2 run, vec2 ahead, vec2 insidePx, vec2 invSize,
        sampler2D depthTex, float farPlane) {
    vec2 at = run + ahead;
    float q = fx_inverse_depth((insidePx + at + 0.5) * invSize, depthTex, farPlane);
    float beyond = q - insideQ - dot(slope, at);
    if (dev < 0.0) {
        return abs(beyond - dev) <= 3e-4;
    }
    if (beyond <= 3e-4 && fx_is_fold(q, insideQ, at, invSize)) {
        return true;
    }
    for (int i = 0; i < 2; i++) {
        vec2 side = i == 0 ? vec2(4.0, 0.0) : vec2(0.0, 4.0);
        float qa = fx_inverse_depth((insidePx + run - side + 0.5) * invSize, depthTex, farPlane);
        float qb = fx_inverse_depth((insidePx + run + side + 0.5) * invSize, depthTex, farPlane);
        float a = qa - insideQ - dot(slope, run - side);
        float b = qb - insideQ - dot(slope, run + side);
        if (max(a, b) <= 3e-4 && max(a, b) >= -3e-4 && fx_is_fold(min(qa, qb), insideQ, run, invSize)) {
            return true;
        }
    }
    return false;
}

// world, ruling P4-R21 (I3): how much of a world-anchored offset `off` (uv) a pixel takes, 0 to 1. The offset shrinks
// continuously toward the first edge ahead of the pixel: another layer, the foot of another surface, the sky or the
// frame border. With the distance e to that edge (1 pixel margin, so the linear colour tap stays on the
// surface) and the offset length L, the factor is 1.5 x - 0.5 x^3 at x = e / (3 L): the full offset from 3 L on, and
// never more than 0.5 e. The slope along the offset is at most 0.5, so no part of a surface shows twice.
// surface is fx_footprint at the pixel. Along a plane 1 / depth is linear. Where it falls behind the plane without a
// jump the surface folds away from the viewer (the top edge of a block) and the march goes on. Where it rises above
// the plane another surface stands in front, unless it is a block outline (fx_on_outline). The hand is no edge: DepthSnap
// and SceneSnap hold the world behind it. At most 18 depth taps, and up to 5 more for each tap on an outline.
float fx_fade_offset(
    vec2 uv,
    vec2 off,
    vec4 surface,
    vec2 invSize,
    sampler2D depthTex,
    float farPlane
) {
    float len = length(off / invSize);
    if (len < 0.01) {
        return 1.0;
    }
    // Distances run along the offset in units of its length. The depth taps are nearest, so the plane is read at the
    // centres of the pixels they return.
    vec2 border = mix(uv, 1.0 - uv, step(0.0, off)) / max(abs(off), 1e-6);
    float reach = min(3.0, min(border.x, border.y));
    float stepLen = reach / float(FX_FADE_STEPS);
    vec2 slope = surface.yz;
    float inside = 0.0;
    float insideQ = surface.w;
    vec2 insidePx = floor(uv / invSize);
    float outside = reach;
    float outsideQ = 0.0;
    vec2 outsidePx = insidePx;
    float lineWidth = 0.5 + 1.25 * max(1.0, 1.0 / (1920.0 * invSize.x));
    int halvings = -1;
    bool folded = false;
    for (int i = 0; i < FX_FADE_TAPS && inside < reach - 1e-4; i++) {
        float s = halvings < 0 ? min(inside + stepLen, reach) : 0.5 * (inside + outside);
        vec2 src = uv + off * s;
        vec2 px = floor(src / invSize);
        float q = fx_inverse_depth(src, depthTex, farPlane);
        vec2 run = px - insidePx;
        float dev = q - insideQ - dot(slope, run);
        if (abs(dev) <= 3e-4 + 3e-6 * length(run)) {
            inside = s;
            insideQ = q;
            insidePx = px;
        } else if (abs(abs(dev) - insideQ / 256.0) <= 0.001 * insideQ + lineWidth * (abs(slope.x) + abs(slope.y))
                && fx_on_outline(dev, insideQ, slope, run, floor((src + off / len * 4.0) / invSize) - px, insidePx, invSize,
                        depthTex, farPlane)) {
            inside = s;
        } else {
            outside = s;
            outsideQ = q;
            outsidePx = px;
            halvings = max(halvings, 0);
        }
        if (halvings >= 0 && ++halvings > FX_FADE_REFINE) {
            run = outsidePx - insidePx;
            if (folded || outsideQ > insideQ + dot(slope, run)
                    || !fx_is_fold(outsideQ, insideQ, run, invSize)) {
                break;
            }
            vec2 ahead = mix(vec2(-2.0), vec2(2.0), step(0.0, off));
            vec2 at = (outsidePx + 0.5) * invSize;
            vec2 next = (vec2(fx_inverse_depth(at + vec2(ahead.x, 0.0) * invSize, depthTex, farPlane),
                    fx_inverse_depth(at + vec2(0.0, ahead.y) * invSize, depthTex, farPlane)) - outsideQ) / ahead;
            if (dot(next, off / invSize) > dot(slope, off / invSize)) {
                break;
            }
            folded = true;
            slope = next;
            inside = outside;
            insideQ = outsideQ;
            insidePx = outsidePx;
            outside = reach;
            halvings = -1;
        }
    }
    float x = clamp((outside - 1.0 / len) / 3.0, 0.0, 1.0);
    return x * (1.5 - 0.5 * x * x);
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

// world, ruling P4-R25 (B2): true where a linear colour tap at uv would mix in a pixel of the hand. The picture behind the
// hand is in SceneSampler, the main colour before the hand was drawn.
bool fx_hand_near(vec2 uv, sampler2D handTex, vec2 invSize) {
    vec2 low = (floor(uv / invSize - 0.5) + 0.5) * invSize;
    float hand = 1.0;
    for (int i = 0; i < 4; i++) {
        hand = min(hand, textureLod(handTex, low + vec2(float(i & 1), float(i >> 1)) * invSize, 0.0).r);
    }
    return hand < 1.0;
}

// world, ruling P4-R21 (N3): uv, or the centre of its pixel when the linear colour tap at uv would mix two layers:
// depths that differ by more than ground seen from a low eye does over 2 pixels.
vec2 fx_one_layer(vec2 uv, sampler2D depthTex, vec2 invSize, float farPlane) {
    vec2 low = (floor(uv / invSize - 0.5) + 0.5) * invSize;
    float near = 0.0;
    float far = 1e6;
    for (int i = 0; i < 4; i++) {
        float q = fx_inverse_depth(low + vec2(float(i & 1), float(i >> 1)) * invSize, depthTex, farPlane);
        near = max(near, q);
        far = min(far, q);
    }
    bool mixed = 1.0 / far - 1.0 / near > 0.1 + 2.0 * invSize.y / (near * near);
    return mixed ? (floor(uv / invSize) + 0.5) * invSize : uv;
}

// world, library 4.2: 1 on sky pixels (depth 1 in DepthSnap), 0 elsewhere
float fx_sky_mask(
    float depth
) {
    return depth >= 1.0 ? 1.0 : 0.0;
}
