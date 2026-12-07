// include/fx/edges.glsl: Sobel edge term and the visual-disconnection edge scene (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// edges, library visual/visual_disconnection (F2): Sobel on luminance, 4 taps at plus and minus 0.012 h on a 4-tap pre-blur, 0 to 1
float fx_edges(
    vec2 uv,
    sampler2D tex,
    vec2 invSize
) {
    return 0.0;
}

// edges, library visual/environmental_patterning and visual/geometry (F2): local luminance variance 0 to 1 from 4 taps, so flat sky and water stay clean
float fx_variance(
    vec2 uv,
    sampler2D tex,
    vec2 invSize
) {
    return 0.0;
}

// edges, library visual/visual_disconnection (F2) levels 3 and 4: mix(scene * sceneDim, edges, edgeMix), dark centre disc, slow spin by tunnelAngle (radians)
vec3 fx_disconnection(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    vec2 invSize,
    float aspect,
    float discLevel,
    float edgeMix,
    float sceneDim,
    float centreDark,
    float tunnelAngle
) {
    return c;
}
