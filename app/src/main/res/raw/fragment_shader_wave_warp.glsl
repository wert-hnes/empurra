#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform float uAmplitudePx;
uniform float uWavelengthPx;
uniform float uDirection;
uniform float uSpeedHz;
uniform float uPhase;
uniform float uWaveShape;
uniform float uPinning;
uniform float uTime;
uniform vec2 uResolution;
varying vec2 vTexSamplingCoord;

float wave(float p) {
  float x = fract(p / 6.28318530718);
  if (uWaveShape < 0.5) return sin(p);
  if (uWaveShape < 1.5) return 1.0 - 4.0 * abs(x - 0.5);
  if (uWaveShape < 2.5) return 2.0 * x - 1.0;
  return x < 0.5 ? 1.0 : -1.0;
}
void main() {
  vec2 uv = vTexSamplingCoord;
  vec2 px = uv * uResolution;
  vec2 axis = vec2(cos(uDirection), sin(uDirection));
  vec2 normal = vec2(-axis.y, axis.x);
  float along = dot(px, normal);
  float phase = (along / max(uWavelengthPx, 1.0)) * 6.28318530718 - uTime * uSpeedHz * 6.28318530718 + uPhase;
  float pin = 1.0;
  if (uPinning > 0.5 && uPinning < 1.5) {
    pin = smoothstep(0.0, 0.08, min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y)));
  } else if (uPinning > 1.5 && uPinning < 2.5) {
    pin = smoothstep(0.0, 0.08, min(uv.y, 1.0 - uv.y));
  } else if (uPinning > 2.5) {
    pin = smoothstep(0.0, 0.08, min(uv.x, 1.0 - uv.x));
  }
  float displacement = wave(phase) * uAmplitudePx * pin;
  vec2 warped = uv + axis * (displacement / max(uResolution, vec2(1.0)));
  warped = clamp(warped, vec2(0.001), vec2(0.999));
  gl_FragColor = texture2D(uTexSampler, warped);
}
