#version 150

in vec2 coord;
in vec2 size;
in float fade;
in float joint;
in float gloss;
flat in vec4 info;
flat in int kind;
in vec3 upper;
flat in vec2 limit;

uniform float BeamTime;
uniform float Daylight;

out vec4 fragColor;

// 颜色一律按线性亮度混合，最后再换回屏幕值，过渡才不发灰。
vec3 lin(int c) {
    vec3 v = vec3((c >> 16) & 255, (c >> 8) & 255, c & 255) / 255.0;
    return mix(v / 12.92, pow((v + 0.055) / 1.055, vec3(2.4)), step(0.04045, v));
}
vec3 encode(vec3 c) {
    c = clamp(c, 0.0, 1.0);
    return mix(c * 12.92, 1.055 * pow(max(c, vec3(1e-5)), vec3(1.0 / 2.4)) - 0.055, step(0.0031308, c));
}

float hash(ivec2 p) {
    uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u;
    h = (h ^ (h >> 13)) * 1274126177u;
    return float((h ^ (h >> 16)) & 65535u) / 65535.0;
}
float noise(vec2 p) {
    vec2 i = floor(p), f = p - i;
    ivec2 n = ivec2(i);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(n), hash(n + ivec2(1, 0)), f.x), mix(hash(n + ivec2(0, 1)), hash(n + ivec2(1, 1)), f.x), f.y);
}
float fbm(vec2 p) {
    return 0.55 * noise(p) + 0.3 * noise(p * 2.1 + 7.0) + 0.15 * noise(p * 4.3 + 19.0);
}

// 主色、外缘、裂口，和炮身内细光的外缘
vec3 main_, blend_, tear_, rim_;
const int RED = 0xFF4F6D, GREEN = 0x2FDF9A, BLUE = 0x4A84FF, GOLD = 0xFFC861, CYAN = 0x4FDCFF, VIOLET = 0x9A62FF;
// 带辅色时，外缘取主辅两色相加的颜色：红绿为金、绿蓝为青、红蓝为紫。
void palette(int m, int a) {
    int c = m == 1 ? RED : m == 2 ? GREEN : m == 3 ? GOLD : m == 4 ? BLUE : m == 5 ? 0xD070FF : m == 6 ? CYAN : 0xE6F0FF;
    int x = c, e = c, o = m == 1 ? 0xFF9D8A : m == 2 ? 0x8FF5C0 : m == 3 ? 0xFFE6A8 : m == 4 ? 0x86C4FF : m == 5 ? 0xF0B0FF : m == 6 ? 0xB0F2FF : 0xA9BFFF;
    if (m == 7) { x = 0xA8C4FF; e = 0x6F9BFF; }
    else if (a > 0) {
        int k = m * 8 + a;
        x = o = k == 10 || k == 17 ? GOLD : k == 12 || k == 33 ? VIOLET : CYAN;
        e = k == 10 ? 0xD8F06A : k == 12 ? 0x9A5CFF : k == 17 ? 0xFFB050 : k == 20 ? 0x4FB4FF : k == 33 ? 0xFF4FA0 : 0x4FE8C8;
    }
    rim_ = lin(o);
    main_ = lin(c);
    blend_ = lin(x);
    tear_ = lin(e);
    // 白光白天压成浅蓝，免得和云混在一起。
    if (m == 7) {
        main_ = mix(main_, lin(0x9CBCFF), Daylight);
        blend_ = mix(blend_, lin(0x5F8CF0), Daylight);
        tear_ = mix(tear_, lin(0x3F6CE0), Daylight);
    }
}
vec3 ramp(float q) {
    return mix(mix(main_, blend_, smoothstep(0.3, 0.85, q)), tear_, 0.45 * smoothstep(0.8, 1.0, q));
}

vec3 body = vec3(0.0), light = vec3(0.0);
float cover = 0.0;
void over(vec3 k, float a) {
    a = clamp(a, 0.0, 1.0);
    body = body * (1.0 - a) + k * a;
    cover = cover * (1.0 - a) + a;
}

// 顺着光拉长的细丝：along 越小拉得越长。
float silk(float along, float across, float seed) {
    float bend = 0.5 * noise(vec2(along * 0.6, across * 0.35 + seed));
    return 0.65 * noise(vec2(along, across + bend + seed)) + 0.35 * noise(vec2(along * 1.7 + 11.0, across * 2.3 + bend + seed));
}

void column() {
    float R = size.x, m = size.y, L = info.w, t = BeamTime / L;
    float s = coord.x / L, y = coord.y;
    float mouth = 0.0, r = R;
    if (m < 14.0 * R && m < 500.0) {
        // 口部：从部件处张开，鼓出一团再收成光柱。与 BeamPainter.mouth 一致。
        float u = clamp(m / (2.4 * R), 0.0, 1.0), g = (m - 2.4 * R) / (1.2 * R);
        r = mix(0.15, R, 1.0 - pow(1.0 - u, 2.0)) * (1.0 + 0.12 * exp(-g * g));
        mouth = exp(-m / (1.3 * R));
    }
    float w = y / r, q = abs(w);
    // 几层细丝用不同的速度往前奔，快的在里面。
    float slow = silk(s * 0.28 - t * 2.2, w * 3.0, 3.0), quick = silk(s * 0.42 - t * 5.0, w * 5.5, 31.0);
    float swell = noise(vec2(s * 0.35 - t * 3.0, 70.0));
    // 边缘不是一条线：细丝伸到哪里，光就亮到哪里。
    float edge = q + (slow - 0.5) * 0.42 * smoothstep(0.15, 0.8, q);
    vec3 deep = main_ * main_ * 0.55 + main_ * 0.35, k = mix(mix(deep, main_, smoothstep(0.35, 0.65, slow)), blend_, smoothstep(0.50, 0.98, edge));

    float halo = pow(clamp(1.0 - (q - 0.5) / 1.75, 0.0, 1.0), 3.0) * joint;
    // 光晕从出口的光球里长出来，起点不留切边。
    if (m < 0.6) halo *= smoothstep(0.04, 0.6, m);
    vec3 aura = mix(main_, blend_, smoothstep(0.7, 1.5, q));
    light = aura * halo * 0.30 * (1.0 - Daylight);
    over(aura, halo * 0.55 * Daylight);

    // 光身：里浓外淡，被细丝梳出明暗。
    float veil = exp(-pow(max(edge, 0.0) / 0.88, 3.6));
    over(k, 0.96 * veil);
    over(mix(main_, vec3(1.0), 0.35), 0.8 * smoothstep(0.55, 0.85, quick) * exp(-pow(q / 0.75, 3.0)));

    // 白芯：从正中往外化开，边上被细丝撕成一缕一缕。
    float width = 0.25 + 0.20 * mouth + 0.10 * (swell - 0.5) + 0.34 * (quick - 0.5);
    float hot = exp(-pow(q / max(width, 0.05), 2.6));
    over(mix(main_, vec3(1.0), 0.45), 0.8 * exp(-pow(q / (max(width, 0.05) * 1.5), 2.2)));
    over(vec3(1.0), 0.98 * hot);

    // 裂口：顺着光的细长缝，露出偏辅色的混合色，缝边发亮。
    float path = 0.55 * (noise(vec2(s * 0.30 - t * 3.4, 90.0)) - 0.5), lane = w * 4.2 + path * 4.0;
    float ridge = abs(silk(s * 0.33 - t * 4.2, lane, 57.0) - 0.5);
    float open_ = smoothstep(0.42, 0.62, noise(vec2(s * 0.55 - t * 4.2, lane * 0.8 + 120.0))) * (1.0 - 0.8 * mouth);
    float slit = (1.0 - smoothstep(0.02, 0.075, ridge)) * open_ * exp(-pow(q / 0.5, 4.0));
    over(mix(tear_, vec3(1.0), 0.10), 0.88 * slit);
    light *= 1.0 - cover;
}

const vec3 INK = vec3(0.0092, 0.0160, 0.0452);
float pixel = 0.01;

float open(float x) {
    float m = 1.0 - clamp(x / 0.7, 0.0, 1.0);
    return 0.3 + 0.7 * (1.0 - m * m);
}

// 炮身内的光：像绷紧的丝弦，暗处透而深，亮处白热。gloss 是它映着中间光球的高光，随视角顺着弦滑动。
void jet() {
    float len = limit.x, from = limit.y, s = coord.x, y = abs(coord.y), t = BeamTime;
    int ends = int(joint * 8.0 + 0.5), a = ends % 3, z = ends / 3;
    float f = from < -31.0 ? 0.0 : exp(-pow((s - from) / (s < from ? 1.1 : 0.28), 2.0));
    // 高光之外，再有几处细碎的闪光慢慢往前走。
    float glint = pow(noise(vec2(s * 1.1 - t * 1.3, 5.0)), 3.0) * 1.3, sheen = clamp(gloss + 0.55 * glint + f, 0.0, 1.0);
    float node = 0.0;
    if (a != 2) node += exp(-s / 0.30);
    if (z != 2) node += exp(-(len - s) / 0.30);

    float wide = 0.046 * (1.0 + 0.8 * sheen);
    if (a == 1) wide *= open(s);
    if (z == 1) wide *= open(len - s);
    // 远处不到一个像素宽的，按一个像素画，相应变淡。
    float w = max(wide, pixel * 1.3), thin = sqrt(wide / w), q = y / w, power = (0.75 + 0.25 * info.z) * thin;

    // 颜色顺着弦从主色流到外缘色，暗处沉、亮处浮。
    float turn = smoothstep(0.12, 0.92, s / max(len, 0.01) + 0.06 * sin(t * 0.7 + s));
    vec3 hue = mix(main_, rim_, 0.88 * turn), deep = hue * (0.30 + 0.55 * hue), k = mix(deep, hue, smoothstep(0.05, 0.55, sheen + 0.5 * node));
    // 大而淡的一层晕，几道光交错的地方自然亮起来。
    float mist = pow(clamp(1.0 - y / 0.33, 0.0, 1.0), 3.0), near_ = exp(-pow(q / 1.5, 1.3));
    over(INK, 0.22 * Daylight * power * pow(clamp(1.0 - q / 4.4, 0.0, 1.0), 3.0));
    light = (hue * mist * (0.004 + 0.012 * sheen) + hue * near_ * (0.02 + 0.07 * sheen)) * power * (1.0 - Daylight);
    over(mix(k, k * k, 0.4 * Daylight), exp(-pow(q / 0.95, 2.0)) * power * mix(0.50, 0.92, max(sheen, 0.55 * Daylight)));
    // 亮芯：暗处只是一丝淡彩，高光处才烧成白色。
    float core = exp(-pow(q / (0.26 + 0.26 * sheen), 2.0));
    over(mix(hue, vec3(1.0), 0.45 + 0.55 * smoothstep(0.15, 0.6, sheen + 0.6 * node)), core * power * (0.35 + 0.65 * smoothstep(0.05, 0.5, sheen + node)));
    // 接着部件和光源的一头藏进光球里，悬在半路的一头淡出。
    float keep = (a == 0 ? smoothstep(0.2, 0.55, s) : a == 1 ? smoothstep(0.02, 0.13, s) : smoothstep(0.0, 0.35, s))
            * (z == 0 ? smoothstep(0.2, 0.55, len - s) : z == 1 ? smoothstep(0.02, 0.13, len - s) : smoothstep(0.0, 0.35, len - s));
    light *= (1.0 - 0.9 * cover) * keep;
    body *= keep;
    cover *= keep;
}

// 部件里的光球：白热的球心，边缘和外晕是照来的光的颜色。
void ball() {
    float q = length(coord) / limit.x, aa = pixel / limit.x;
    float halo = pow(clamp(1.0 - (q - 0.7) / 1.8, 0.0, 1.0), 2.2);
    vec3 soft = mix(main_, vec3(1.0), 0.3);
    light = soft * halo * (info.x > 6.5 ? 0.12 : 0.20) * (1.0 - Daylight);
    over(soft, 0.5 * halo * Daylight);
    float inside = 1.0 - smoothstep(0.82 - aa, 1.0 + aa, q);
    over(mix(vec3(1.0), mix(main_, vec3(1.0), 0.5), smoothstep(0.55, 0.95, q)), inside);
    light *= 1.0 - inside;
}

// 一笔线条：夜里带微光，白天垫一道深色。d 是离线条中心的距离，width 是线宽。
void stroke(float d, float px, float width, float a) {
    float h = max(width * 0.5, px * 0.45), k = a * min(1.0, width / (px * 1.3) + 0.15);
    over(INK, 0.5 * k * Daylight * (1.0 - smoothstep(h * 1.6, h * 2.6 + px, d)));
    light += upper * 0.012 * k * (1.0 - Daylight) * (1.0 - smoothstep(h, h * 3.2 + px, d));
    over(upper, k * (1.0 - smoothstep(h - px * 0.5, h + px * 0.6, d)));
}

// 圆：只有一圈，或者镜面带内圈，或者一圈向内的刻度。
void ring() {
    int style = int(limit.y + 0.0001);
    float r = limit.x, width = fract(limit.y + 0.0001) * 0.1, d = length(coord);
    float px = max(0.0005, 0.75 * length(vec2(dFdx(d), dFdy(d))));
    if (style == 2) {
        float turn = atan(coord.y, coord.x) / 6.2831853 * 32.0, t = abs(fract(turn) - 0.5) * 6.2831853 / 32.0 * d;
        float band = smoothstep(r * 0.87 - px, r * 0.87 + px, d) * (1.0 - smoothstep(r * 0.98 - px, r * 0.98 + px, d));
        // 远看刻度挤在一起时，化成淡淡的一圈。
        float close = smoothstep(0.9, 2.2, r * 0.19 / pixel);
        if (band > 0.0) over(upper, band * mix(0.18, (1.0 - smoothstep(width * 0.5, width * 0.5 + pixel, t)) * 0.8, close));
        return;
    }
    if (style == 1) {
        float inside = 1.0 - smoothstep(r - px, r + px, d);
        over(mix(mix(INK, upper, 0.12), INK, Daylight), mix(0.34, 0.5, Daylight) * inside);
        stroke(abs(d - r * 0.76), px, width * 0.45, 0.8);
    }
    stroke(abs(d - r), px, width, 1.0);
}

// 直线；半径一栏不为 0 时是晶体的面。
void edge() {
    if (limit.x > 0.0) over(upper, 1.0);
    else stroke(abs(coord.y), pixel, limit.y * 0.1, 1.0);
}

void bead() {
    float q = length(coord) / limit.x;
    over(upper, pow(clamp(1.0 - q, 0.0, 1.0), 1.3) * 1.3);
    over(vec3(1.0), 1.0 - smoothstep(0.08, 0.36, q));
}

// 罩在部件外面的透明球。
void globe() {
    float r = limit.x, d = length(coord), q = d / r;
    if (q < 1.0) over(mix(upper, mix(INK, upper, 0.10), Daylight),
            mix(0.03 + 0.05 * q * q + 0.16 * pow(q, 6.0), 0.26 + 0.22 * pow(q, 4.0), Daylight));
    stroke(abs(d - r), pixel, 0.012, mix(0.75, 0.95, Daylight));
}

// 光柱出口的光球：白热的球心，边缘是主炮的颜色，里面有缓慢翻涌的流光。
void muzzle() {
    float b = limit.x * (1.0 + 0.025 * sin(BeamTime * 5.0)), d = length(coord), q = d / b, power = info.z;
    vec2 u = coord / b;
    float n = fbm(u * 1.6 + vec2(BeamTime * 0.7, -BeamTime * 0.5) + 40.0);
    vec3 rim = mix(main_, blend_, smoothstep(0.35, 0.65, n)), pale = mix(rim, vec3(1.0), 0.6);
    float halo = (0.55 + 0.35 * power) * pow(clamp(1.0 - (q - 0.8) / 1.6, 0.0, 1.0), 2.2);
    light = rim * halo * (1.0 - Daylight);
    over(rim, 0.8 * halo * Daylight);
    float inside = 1.0 - smoothstep(0.80, 1.06, q);
    over(mix(pale, rim, smoothstep(0.55, 0.98, q)), 0.97 * inside);
    over(vec3(1.0), 0.97 * (1.0 - smoothstep(0.30, 0.86, q + (n - 0.5) * 0.5)));
    light *= 1.0 - inside;
}

// 摄像机进到光柱里：只看得到外层内壁的流光，没有白芯。
void inner() {
    float L = info.w, s = coord.x / L, t = BeamTime / L, a = abs(coord.y);
    float n = fbm(vec2(s * 0.55 - t * 5.0, a * 1.7 + 3.0)), n2 = fbm(vec2(s * 0.9 - t * 8.0, a * 3.1 + 31.0));
    vec3 k = ramp(clamp(0.55 + (n - 0.5) * 1.6, 0.0, 1.0));
    over(k * (0.75 + 0.5 * n2), info.z * (0.45 + 1.1 * n2));
}

void main() {
    palette(int(info.x), int(info.y));
    // 一个像素有多宽（格），画细线时用来抗锯齿。
    pixel = max(0.0005, 0.7 * max(length(dFdx(coord)), length(dFdy(coord))));
    if (kind == 0) column();
    else if (kind == 1) jet();
    else if (kind == 2) ball();
    else if (kind == 3) inner();
    else if (kind == 4) ring();
    else if (kind == 5) edge();
    else if (kind == 6) bead();
    else if (kind == 7) muzzle();
    else globe();

    vec3 color = (cover > 0.001 ? encode(body / cover) * cover : vec3(0.0)) + encode(light);
    if (fade <= 0.002 || cover + color.r + color.g + color.b < 0.004) discard;
    fragColor = vec4(color, cover) * fade;
}
