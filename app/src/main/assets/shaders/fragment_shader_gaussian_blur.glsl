#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uResolution;
uniform float uRadiusPx;
varying vec2 vTexSamplingCoord;

void main() {
    vec2 stepUv = vec2(uRadiusPx) / max(uResolution, vec2(1.0));
    vec4 sum = texture2D(uTexSampler, vTexSamplingCoord) * 0.20;
    sum += texture2D(uTexSampler, vTexSamplingCoord + vec2(stepUv.x, 0.0)) * 0.12;
    sum += texture2D(uTexSampler, vTexSamplingCoord - vec2(stepUv.x, 0.0)) * 0.12;
    sum += texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, stepUv.y)) * 0.12;
    sum += texture2D(uTexSampler, vTexSamplingCoord - vec2(0.0, stepUv.y)) * 0.12;
    sum += texture2D(uTexSampler, vTexSamplingCoord + stepUv) * 0.07;
    sum += texture2D(uTexSampler, vTexSamplingCoord - stepUv) * 0.07;
    sum += texture2D(uTexSampler, vTexSamplingCoord + vec2(stepUv.x, -stepUv.y)) * 0.07;
    sum += texture2D(uTexSampler, vTexSamplingCoord + vec2(-stepUv.x, stepUv.y)) * 0.07;
    gl_FragColor = sum;
}
