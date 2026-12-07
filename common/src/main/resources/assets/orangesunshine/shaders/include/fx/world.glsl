// include/fx/world.glsl: depth to world position, plane pick, reprojection and periodic noise (library section 4.2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// world, library 4.2 worldPos: NDC from uv and DepthSnap times InvViewProj, plus CameraPosFrac, so the result stays small enough for float noise (F1, F2)
vec3 fx_world_pos(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec3 camFrac
) {
    return vec3(0.0);
}

// world, library 4.2 planeOf: normal from screen-space derivatives of the world position (two extra depth taps) snapped to an axis, 0 = xz, 1 = xy, 2 = zy
int fx_plane_of(
    vec2 uv,
    sampler2D depthTex,
    mat4 invViewProj,
    vec3 camFrac,
    vec2 invSize
) {
    return 0;
}

// world, library 4.2 reproject: the screen UV of a camera-relative world point (ViewProj times the point)
vec2 fx_reproject(
    vec3 camRelPos,
    mat4 viewProj
) {
    return vec2(0.0);
}

// world, library 4.2 periodic noise: value noise of p (blocks) with `cells` cells over the 60 block wrap, so the CameraPosFrac wrap shows no seam; 0 to 1
float fx_noise_periodic(
    vec3 p,
    float cells,
    float seed
) {
    return 0.0;
}

// world, library 4.2: 1 on hand pixels (HandDepthSampler below 1), 0 elsewhere
float fx_hand_mask(
    float handDepth
) {
    return 0.0;
}

// world, library 4.2: 1 on sky pixels (depth 1 in DepthSnap), 0 elsewhere
float fx_sky_mask(
    float depth
) {
    return 0.0;
}
