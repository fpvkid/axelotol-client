#version 150

#moj_import <minecraft:light.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

#ifdef ARMOR_PREVIEW
layout(std140) uniform ArmorPreview {
    mat4 PreviewToModel;
};
#endif

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexTint;
out vec2 faceLight;
out vec4 lightMapColor;
out vec2 texCoord0;
out float worldY;
out vec3 viewPos;
out vec3 viewNormal;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;

#ifdef ARMOR_PREVIEW
    sphericalVertexDistance = 0.0;
    cylindricalVertexDistance = 0.0;
    worldY = (PreviewToModel * vec4(Position, 1.0)).y;
    lightMapColor = vec4(1.0);
#else
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
#ifdef ARMOR_MATERIAL
    float originY = float((UV1.y << 16) | (UV1.x & 65535)) / 4096.0;
    worldY = Position.y - originY;
#else
    worldY = Position.y + float(CameraBlockPos.y) - CameraOffset.y;
#endif
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
#endif

    vec2 light = minecraft_compute_light(Light0_Direction, Light1_Direction, Normal);
    faceLight = vec2(minecraft_mix_light_separate(light, vec4(1.0)).r,
                     minecraft_mix_light_separate(-light, vec4(1.0)).r);

    texCoord0 = UV0;
    vertexTint = Color;

    viewPos = view.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
}
