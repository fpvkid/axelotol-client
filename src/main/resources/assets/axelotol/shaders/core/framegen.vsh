#version 150

out vec2 texCoord;

void main() {
    vec2 verts[6] = vec2[](
        vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(1.0, 1.0),
        vec2(-1.0, -1.0), vec2(1.0, 1.0), vec2(-1.0, 1.0)
    );
    vec2 p = verts[gl_VertexID];
    gl_Position = vec4(p, 0.0, 1.0);
    texCoord = vec2(p.x, -p.y) * 0.5 + 0.5;
}
