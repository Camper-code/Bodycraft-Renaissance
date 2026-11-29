#version 150
// Literal per-vertex projection selection, no extra stage/target/geometry.
in vec3 Position;
out vec2 worldUv;
uniform float Zoom;
uniform float LensRadius;
void main() {
    vec4 normalClip = vec4(Position, 1.0);
    vec4 scopeClip = vec4(Position.xy * Zoom, Position.z, 1.0);
    // Decide using the destination lens boundary, not the unzoomed radius.
    bool insideScope = dot(scopeClip.xy, scopeClip.xy)
                       <= LensRadius * LensRadius * scopeClip.w * scopeClip.w;
    gl_Position = insideScope ? scopeClip : normalClip;
    worldUv = Position.xy;
}
