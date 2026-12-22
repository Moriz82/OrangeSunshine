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

// The surface step from the point at homogeneous position h (InvViewProj times NDC, w is 1 / linear depth) to the
// neighbour pixel at `side` pixels: x is the distance in blocks, y the change of 1 / depth per pixel along the axis.
vec2 fx_surface_step(vec2 uv, vec2 side, vec4 h, sampler2D depthTex, mat4 invViewProj, vec2 invSize) {
    vec2 at = uv + side * invSize;
    vec4 n = invViewProj * vec4(at * 2.0 - 1.0, textureLod(depthTex, at, 0.0).r * 2.0 - 1.0, 1.0);
    return vec2(length(n.xyz / n.w - h.xyz / h.w), (n.w - h.w) * (side.x + side.y));
}

// world, library 4.1 distance rule (ruling P4-R15, I3): x is the pixel footprint in blocks per pixel at uv, the larger
// of the x and y steps to a neighbour pixel on the surface. Each step takes the nearer of the two neighbours, so a depth
// edge beside the pixel does not count, and floors seen at a grazing angle count their foreshortening. y and z are the
// change of 1 / depth per pixel to the right and up, which is constant over a plane.
vec3 fx_footprint(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec2 invSize
) {
    vec4 h = invViewProj * vec4(uv * 2.0 - 1.0, textureLod(depthTex, uv, 0.0).r * 2.0 - 1.0, 1.0);
    vec2 r = fx_surface_step(uv, vec2(1.0, 0.0), h, depthTex, invViewProj, invSize);
    vec2 l = fx_surface_step(uv, vec2(-1.0, 0.0), h, depthTex, invViewProj, invSize);
    vec2 u = fx_surface_step(uv, vec2(0.0, 1.0), h, depthTex, invViewProj, invSize);
    vec2 d = fx_surface_step(uv, vec2(0.0, -1.0), h, depthTex, invViewProj, invSize);
    vec2 sx = r.x < l.x ? r : l;
    vec2 sy = u.x < d.x ? u : d;
    return vec3(max(sx.x, sy.x), sx.y, sy.y);
}

// 1 / linear depth at uv, linear in the pixel position over a plane, near 0 on the sky.
float fx_inverse_depth(vec2 uv, sampler2D depthTex, float farPlane) {
    float d = textureLod(depthTex, uv, 0.0).r;
    return d < 1.0 ? 1.0 / fx_linearize(d, FX_NEAR_PLANE, farPlane) : 1e-6;
}

// The march of fx_fade_offset: steps to 3 times the offset, halvings of a step that may hold an edge, and the most taps.
const int FX_FADE_STEPS = 8;
const int FX_FADE_REFINE = 3;
const int FX_FADE_TAPS = 16;

// world, ruling P4-R21 (I3): how much of a world-anchored offset `off` (uv) a pixel takes, 0 to 1. The offset shrinks
// continuously toward the first edge ahead of the pixel: another layer, the foot of another surface, the hand, the sky
// or the frame border. With the distance e to that edge (1 pixel margin, so the linear colour tap stays on the
// surface) and the offset length L, the factor is 1.5 x - 0.5 x^3 at x = e / (3 L): the full offset from 3 L on, and
// never more than 0.5 e. The slope along the offset is at most 0.5, so no part of a surface shows twice.
// surface is fx_footprint at the pixel. Along a plane 1 / depth is linear. Where it falls behind the plane without a
// jump the surface folds away from the viewer (the top edge of a block) and the march goes on. Where it rises above
// the plane another surface stands in front. It takes at most 16 depth taps and 16 hand taps, and 2 depth taps at a fold.
float fx_fade_offset(
    vec2 uv,
    vec2 off,
    float depthLinear,
    vec3 surface,
    vec2 invSize,
    sampler2D depthTex,
    sampler2D handTex,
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
    float insideQ = 1.0 / depthLinear;
    vec2 insidePx = floor(uv / invSize);
    float outside = reach;
    float outsideQ = 0.0;
    vec2 outsidePx = insidePx;
    int halvings = -1;
    bool folded = false;
    for (int i = 0; i < FX_FADE_TAPS && inside < reach - 1e-4; i++) {
        float s = halvings < 0 ? min(inside + stepLen, reach) : 0.5 * (inside + outside);
        vec2 src = uv + off * s;
        vec2 px = floor(src / invSize);
        float q = textureLod(handTex, src, 0.0).r < 1.0 ? 1e6 : fx_inverse_depth(src, depthTex, farPlane);
        vec2 run = px - insidePx;
        if (abs(q - insideQ - dot(slope, run)) <= 3e-4 + 3e-6 * length(run)) {
            inside = s;
            insideQ = q;
            insidePx = px;
        } else {
            outside = s;
            outsideQ = q;
            outsidePx = px;
            halvings = max(halvings, 0);
        }
        if (halvings >= 0 && ++halvings > FX_FADE_REFINE) {
            // A fold changes the depth by no more than ground seen from a low eye does over the same pixels.
            run = outsidePx - insidePx;
            if (folded || outsideQ > insideQ + dot(slope, run)
                    || 1.0 / outsideQ - 1.0 / insideQ > 0.1 + invSize.y / (insideQ * insideQ) * max(length(run), 1.0)) {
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

// The distance (h) from the hand at which the depth warps reach their full strength. It is wide enough that a warp of up
// to 0.6 toward the screen centre neither folds nor reads a source on the hand.
const float FX_HAND_ROOM = 0.65;

// The four directions of one hand outline: along the axes (axes 1) or along the diagonals (axes 0), as dot products of a
// point in units of h with (1, 0), (-1, 0), (0, 1), (0, -1) or with the same directions turned by 45 degrees.
vec4 fx_hand_dots(vec2 p, float axes) {
    vec2 q = axes > 0.5 ? p : vec2(p.x + p.y, p.y - p.x) * 0.70710678;
    return vec4(q.x, -q.x, q.y, -q.y);
}

// world, ruling P4-R21 (N3): how far the hand reaches in four directions, in the half of the screen that starts at uv.x
// = left. A half without a hand reaches -1000. For the vertex stage: it scans 32 by 36 points, then 12 by 12 points
// around the farthest hit of each direction, 1728 taps in total.
vec4 fx_hand_reach(float left, float axes, sampler2D handTex) {
    vec2 size = vec2(textureSize(handTex, 0));
    vec2 scale = vec2(size.x / size.y, 1.0);
    vec2 cell = vec2(0.5 / 32.0, 1.0 / 36.0);
    vec4 reach = vec4(-1000.0);
    vec2 at[4] = vec2[4](vec2(0.0), vec2(0.0), vec2(0.0), vec2(0.0));
    for (int i = 0; i < 32 * 36; i++) {
        vec2 uv = vec2(left, 0.0) + (vec2(float(i % 32), float(i / 32)) + 0.5) * cell;
        if (textureLod(handTex, uv, 0.0).r < 1.0) {
            vec4 d = fx_hand_dots(uv * scale, axes);
            for (int k = 0; k < 4; k++) {
                if (d[k] > reach[k]) {
                    reach[k] = d[k];
                    at[k] = uv;
                }
            }
        }
    }
    if (reach.x < -999.0) {
        return reach;
    }
    for (int k = 0; k < 4; k++) {
        for (int i = 0; i < 12 * 12; i++) {
            vec2 uv = at[k] + ((vec2(float(i % 12), float(i / 12)) + 0.5) / 6.0 - 1.0) * cell;
            if (textureLod(handTex, clamp(uv, 0.0, 1.0), 0.0).r < 1.0) {
                reach[k] = max(reach[k], fx_hand_dots(uv * scale, axes)[k]);
            }
        }
    }
    return reach;
}

// world, ruling P4-R21 (N3): the strength of the depth warps at uv, 0 at the outline of the hand and 1 from FX_HAND_ROOM
// on. The image behind the hand does not exist, so a warp that pulls the world out from behind the hand must fill it
// with a patch. This factor shrinks the warp smoothly instead. a and b are the outline of one half (fx_hand_reach).
float fx_hand_room(vec2 uv, vec4 a, vec4 b, float aspect) {
    vec2 p = uv * vec2(aspect, 1.0);
    vec4 d = max(fx_hand_dots(p, 1.0) - a, fx_hand_dots(p, 0.0) - b);
    return smoothstep(0.01, FX_HAND_ROOM, max(max(d.x, d.y), max(d.z, d.w)));
}

// world, ruling P4-R21 (N3): uv, or the centre of its pixel when the linear colour tap at uv would mix two layers: the
// hand and the world, or depths that differ by more than ground seen from a low eye does over 2 pixels.
vec2 fx_one_layer(vec2 uv, sampler2D depthTex, sampler2D handTex, vec2 invSize, float farPlane) {
    vec2 low = (floor(uv / invSize - 0.5) + 0.5) * invSize;
    float hand = 1.0;
    float near = 1.0;
    float far = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 at = low + vec2(float(i & 1), float(i >> 1)) * invSize;
        float q = fx_inverse_depth(at, depthTex, farPlane);
        near = i == 0 ? q : max(near, q);
        far = i == 0 ? q : min(far, q);
        hand = min(hand, textureLod(handTex, at, 0.0).r);
    }
    bool mixed = hand < 1.0 || 1.0 / far - 1.0 / near > 0.1 + 2.0 * invSize.y / (near * near);
    return mixed ? (floor(uv / invSize) + 0.5) * invSize : uv;
}

// world, library 4.2: 1 on sky pixels (depth 1 in DepthSnap), 0 elsewhere
float fx_sky_mask(
    float depth
) {
    return depth >= 1.0 ? 1.0 : 0.0;
}
