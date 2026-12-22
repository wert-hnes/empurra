#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uResolution;
uniform float uOffsetPx;
uniform float uSlices;
uniform float uTime;
varying vec2 vTexSamplingCoord;

void main() {
    float band = floor(vTexSamplingCoord.y * uSlices);
    float phase = uTime * 5.0 + band * 2.39996;
    float shift = sin(phase) * uOffsetPx / max(uResolution.x, 1.0);
    float gate = step(0.08, abs(sin(uTime * 2.0 + band * 1.71)));
    vec2 uv = vTexSamplingCoord + vec2(shift * gate, 0.0);
    uv.x = clamp(uv.x, 0.001, 0.999);
    gl_FragColor = texture2D(uTexSampler, uv);
}
