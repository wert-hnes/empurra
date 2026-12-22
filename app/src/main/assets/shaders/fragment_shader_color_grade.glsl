#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform float uInvertAmount;
uniform float uExposureEv;
varying vec2 vTexSamplingCoord;

void main() {
    vec4 source = texture2D(uTexSampler, vTexSamplingCoord);
    vec3 exposed = clamp(source.rgb * exp2(uExposureEv), 0.0, 1.0);
    vec3 inverted = vec3(1.0) - exposed;
    vec3 result = mix(exposed, inverted, clamp(uInvertAmount, 0.0, 1.0));
    gl_FragColor = vec4(result, source.a);
}
