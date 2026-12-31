#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

// 沿光束的坐标、离轴线的距离（格）
out vec2 coord;
// 半径、离开部件后的距离
out vec2 size;
out float fade;
// 光晕的倍率，接头处一淡一浓
out float joint;
// 炮身内的光映着光球的高光
out float gloss;
// 主色、辅色、份数的亮度、纹样的大小
flat out vec4 info;
// 画法：0 光柱，1 炮身内的光，2 部件里的光球，3 光柱内壁，4 圆，5 直线和面，6 光珠，7 出口光球，8 透明球
flat out int kind;
// 线条的颜色（线性亮度）
out vec3 upper;
// UV2 的原值除以一千：长度与流光的位置，或半径与线宽
flat out vec2 limit;

vec3 lin(vec3 v) {
    return mix(v / 12.92, pow((v + 0.055) / 1.055, vec3(2.4)), step(0.04045, v));
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    kind = int(Normal.z * 8.0 + 0.5);
    coord = UV0;
    size = vec2(UV2.x / 1000.0, UV2.y / 60.0);
    limit = vec2(UV2) / 1000.0;
    fade = Color.a;
    joint = Normal.y;
    gloss = max(Normal.x, 0.0);
    int c = int(Color.r * 255.0 + 0.5);
    info = vec4(float(c / 8), float(c % 8), Color.b, Normal.x * 4.0);
    upper = lin(Color.rgb);
}
