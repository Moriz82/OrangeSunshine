// include/fx/radial_blur.glsl: shared 8-tap radial blur with an edge mask (F2).
// Canonical body (library section 10): no #version, no uniform, in or out declarations, all inputs are parameters.
// Plan 4 Task 5 gives every function its final signature and an identity body. Tasks 8 to 11 fill the bodies in.
// Each parameter list is the contract between the wrapper in shaders/post and the body.
// Conventions: uv is the 0 to 1 screen UV, aspect is width / height, t is Time in seconds, handMask is 1 on hand pixels,
// depthLinear is the linear depth in blocks, lengths named (h) in the library arrive already converted to UV.

// radial_blur, library visual/magnification, field_of_view_alteration, perspective_distortions, visual_disconnection and the breakthroughs (F2): 8 taps toward the centre from `start` (fraction of the half height)
vec3 fx_radial_blur(
    vec3 c,
    vec2 uv,
    sampler2D tex,
    float aspect,
    float amount,
    float start
) {
    return c;
}

// ---- Ported reference: 1.12.2 shaderradialblur.frag (comment only, Plan 4 Tasks 8 to 11 port it) ----
// #version 120
// uniform sampler2D tex0;
// uniform vec2 pixelSize;
// uniform float totalAlpha;
// void main()
// {
//     vec2 newCoords = gl_TexCoord[0].st * (1.0 - pixelSize * 8.0) + pixelSize * 4.0;
//     vec2 pixelMul = (gl_TexCoord[0].st - 0.5) * 4.0 * pixelSize;
//     vec4 newColor = texture2D(tex0, newCoords) * 0.2;
//     newColor += texture2D(tex0, clamp(newCoords + pixelMul, 0.0, 1.0)) * 0.3;
//     newColor += texture2D(tex0, clamp(newCoords + pixelMul * 2.0, 0.0, 1.0)) * 0.22;
//     newColor += texture2D(tex0, clamp(newCoords + pixelMul * 3.0, 0.0, 1.0)) * 0.18;
//     newColor += texture2D(tex0, clamp(newCoords + pixelMul * 4.0, 0.0, 1.0)) * 0.1;
//     if (totalAlpha == 1.0)
//         gl_FragColor = newColor;
//     else
//         gl_FragColor = mix(texture2D(tex0, gl_TexCoord[0].st), newColor, totalAlpha);
// }
