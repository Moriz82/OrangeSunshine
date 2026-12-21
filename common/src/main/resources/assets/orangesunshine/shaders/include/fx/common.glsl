// include/fx/common.glsl: shared constants and colour helpers (moved from include/get_*.glsl, random*.glsl and linear.glsl, library section 9).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.
// The helpers below are real bodies: they are the old include files renamed with the fx_ prefix. They are not effect terms.

const float FX_PI = 3.14159265358979;
const float FX_TAU = 6.28318530717959;

// common, library section 9: luminance weights of the old getBrightness
float fx_luma(vec3 c) {
    return c.r * 0.3086 + c.g * 0.6084 + c.b * 0.0820;
}

// common, library section 9: getDesaturatedColor
vec3 fx_desaturated_colour(vec3 c) {
    return vec3(fx_luma(c));
}

// common, library section 9: getIntensifiedColor
vec3 fx_intensified_colour(vec3 c) {
    float s = 2.0;
    float rr = (1.0 - s) * 0.3086 + s;
    float rg = (1.0 - s) * 0.6084;
    float rb = (1.0 - s) * 0.0820;
    float gr = (1.0 - s) * 0.3086;
    float gg = (1.0 - s) * 0.6084 + s;
    float gb = (1.0 - s) * 0.0820;
    float br = (1.0 - s) * 0.3086;
    float bg = (1.0 - s) * 0.6084;
    float bb = (1.0 - s) * 0.0820 + s;
    vec3 r = vec3(c.r * rr + c.g * rg + c.b * rb, c.r * gr + c.g * gg + c.b * gb, c.r * br + c.g * bg + c.b * bb);
    return clamp(r * r * 10.0, 0.0, 1.0);
}

// common, library section 9: getInvertedColor
vec3 fx_inverted_colour(vec3 c) {
    return vec3(1.0) - c;
}

// common, library section 9: getRotatedColor (rot is 0 to 1 over a full channel rotation)
vec3 fx_rotated_colour(vec3 c, float rot) {
    vec3 result = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float affected = mod(float(i) + rot * 3.0, 3.0);
        int lo = int(floor(affected));
        result[lo] += c[i] * (1.0 - (affected - float(lo)));
        result[int(mod(float(lo + 1), 3.0))] += c[i] * (affected - float(lo));
    }
    return result;
}

// common, library section 9: randomFromSeed
float fx_random_seed(float seed) {
    return fract(mod(seed * 12374.123814, 18034.805912));
}

// common, library section 9: randomFromVec
float fx_random_vec(vec2 v) {
    return fract(sin(dot(v.xy, vec2(12.9898, 78.233))) * 43758.5453);
}

// common: mirrors a uv at the frame border (ruling P4-R15, I8), so a displaced sample outside the frame reads the
// image folded back at the edge, not a clamped, stretched edge row. Exact for -1 to 2, the reach of every warp.
vec2 fx_mirror_uv(vec2 uv) {
    return 1.0 - abs(1.0 - abs(uv));
}

// The level projection near plane in blocks (GameRenderer.getProjectionMatrix, R2Uniforms.NEAR_PLANE).
const float FX_NEAR_PLANE = 0.05;

// common, library section 9: linear. Standard (not reversed) depth buffer value 0 to 1 to the eye distance in blocks.
// Plan 4 Task 7 checked the 1.21.11 convention: JOML perspective without zZeroToOne, no clip control, depth cleared
// to 1, so a depth value is ndc.z * 0.5 + 0.5 (WorldReconstructionTest).
float fx_linearize(float value, float zNear, float zFar) {
    return (2.0 * zNear * zFar) / (zFar + zNear - (value * 2.0 - 1.0) * (zFar - zNear));
}

// common, library section 9: delinearize, the inverse of fx_linearize (distance in blocks to a depth buffer value 0 to 1)
float fx_delinearize(float dist, float zNear, float zFar) {
    return (((zFar + zNear) - ((2.0 * zNear * zFar) / dist)) / (zFar - zNear)) * 0.5 + 0.5;
}

// common, 1.16.5 depth.fsh hueShift: rotates the hue of c by hue radians about the grey axis
vec3 fx_hue_shift(vec3 c, float hue) {
    const vec3 k = vec3(0.57735, 0.57735, 0.57735);
    float cosAngle = cos(hue);
    return c * cosAngle + cross(k, c) * sin(hue) + k * dot(k, c) * (1.0 - cosAngle);
}
