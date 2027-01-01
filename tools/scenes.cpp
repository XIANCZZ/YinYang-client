// A small voxel renderer that paints Zen's own menu backgrounds: block scenery at sunset.
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cmath>
#include <cstdint>
#include <vector>
#include <algorithm>
#include <string>
using std::vector;

struct V {
    float x = 0, y = 0, z = 0;
    V() {}
    V(float a, float b, float c) : x(a), y(b), z(c) {}
    V operator+(V o) const { return {x + o.x, y + o.y, z + o.z}; }
    V operator-(V o) const { return {x - o.x, y - o.y, z - o.z}; }
    V operator*(float s) const { return {x * s, y * s, z * s}; }
    V operator*(V o) const { return {x * o.x, y * o.y, z * o.z}; }
};
static float dot(V a, V b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
static V norm(V a) { float l = sqrtf(dot(a, a)); return a * (1.0f / l); }
static V mix(V a, V b, float t) { return a + (b - a) * t; }
static float clampf(float v, float a, float b) { return v < a ? a : v > b ? b : v; }
static float smooth(float a, float b, float x) { float t = clampf((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
static V hex(int c) { // sRGB hex to linear
    auto f = [](int v) { return powf(v / 255.0f, 2.2f); };
    return {f(c >> 16 & 255), f(c >> 8 & 255), f(c & 255)};
}

static uint32_t hu(int x, int y, int z) {
    uint32_t h = (uint32_t)x * 374761393u + (uint32_t)y * 668265263u + (uint32_t)z * 2147483647u;
    h = (h ^ (h >> 13)) * 1274126177u;
    return h ^ (h >> 16);
}
static float h3(int x, int y, int z) { return (hu(x, y, z) & 0xFFFFFF) / 16777216.0f; }
static float vnoise(float x, float y) {
    int xi = (int)floorf(x), yi = (int)floorf(y);
    float xf = x - xi, yf = y - yi;
    xf = xf * xf * (3 - 2 * xf);
    yf = yf * yf * (3 - 2 * yf);
    float a = h3(xi, yi, 7), b = h3(xi + 1, yi, 7), c = h3(xi, yi + 1, 7), d = h3(xi + 1, yi + 1, 7);
    return (a + (b - a) * xf) * (1 - yf) + (c + (d - c) * xf) * yf;
}
static float fbm(float x, float y, int oct = 5) {
    float s = 0, a = 0.5f;
    for (int i = 0; i < oct; i++) {
        s += a * vnoise(x, y);
        x = x * 2.03f + 11.3f;
        y = y * 2.03f + 7.9f;
        a *= 0.5f;
    }
    return s;
}

enum B : uint8_t {
    AIR, GRASS, DIRT, STONE, SNOW, SNOWGRASS, SPRUCE, SPRUCELOG, DRY, PLANKS, LOG, CAMPLOG, FIRE, BERRY,
    REDLEAF, ORANGELEAF, YELLOWLEAF, BIRCH, WHEAT, BAMBOO, JLEAF, JLOG, MOSS, WATER, POST, LANTERN,
    VINE, AZALEA, RED, DARKWOOD, TALLGRASS, MUD, COBBLE, FERN, GLOWLEAF
};

static const int W = 512, H = 176, D = 768;
static vector<uint8_t> world((size_t)W * H * D, 0);
static inline bool inside(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < W && y < H && z < D; }
static inline uint8_t get(int x, int y, int z) { return inside(x, y, z) ? world[((size_t)z * H + y) * W + x] : 0; }
static inline void put(int x, int y, int z, uint8_t b) { if (inside(x, y, z)) world[((size_t)z * H + y) * W + x] = b; }
static inline void soft(int x, int y, int z, uint8_t b) { if (inside(x, y, z) && !get(x, y, z)) put(x, y, z, b); }
static vector<int> ground((size_t)W * D, 0);
static int &G(int x, int z) { return ground[(size_t)std::clamp(z, 0, D - 1) * W + std::clamp(x, 0, W - 1)]; }

struct Light { V p, c; float r; };
struct Scene {
    V cam;
    float pitch = 0, fov = 74;
    V sunDir, sunCol, ambUp, ambSide;
    V skyTop, skyMid, skyLow, sunGlow, cloud, cloudShade;
    float cloudAmount = 0.5f;
    V fog;
    float fogDensity = 0.002f, fogStart = 0;
    float focus = 30, aperture = 14, maxBlur = 14;
    float rays = 0.3f;
    V rayDir; // where god rays come from
    float exposure = 1.0f, saturation = 1.15f;
    V shadowTint = V(1, 1, 1), lightTint = V(1, 1, 1);
    int waterLevel = -1;
    V waterDeep;
    vector<Light> lights;
    vector<V> embers;
};
static Scene S;

// ---------------- textures ----------------
static bool isSprite(uint8_t b) { return b == FIRE || b == BERRY || b == WHEAT || b == TALLGRASS || b == FERN; }
static bool isLeaf(uint8_t b) { return b == SPRUCE || b == REDLEAF || b == ORANGELEAF || b == YELLOWLEAF || b == JLEAF || b == AZALEA || b == VINE || b == GLOWLEAF; }

static V shade(V c, float k) { return c * powf(k, 2.2f); }

// Returns false where the texture has a hole.
static bool texel(uint8_t b, int face, int u, int v, int bx, int by, int bz, V &out, float &emit) {
    float n = h3(u * 31 + b, v * 17 + face, (bx * 3 + by * 5 + bz * 7) & 3);
    float n2 = h3(u / 2 + b * 9, v / 2, (bx + by + bz) & 3);
    float k = 0.82f + 0.36f * (n * 0.6f + n2 * 0.4f);
    float block = 0.93f + 0.14f * h3(bx, by, bz);
    k *= block;
    emit = 0;
    switch (b) {
    case GRASS:
        if (face == 2) out = shade(hex(0x6d9a3a), k);
        else if (face != 3 && v >= 12 + (int)(3 * h3(u, bx + bz, 3)) - 1) out = shade(hex(0x6d9a3a), k);
        else out = shade(hex(0x7a5636), k);
        return true;
    case SNOWGRASS:
        if (face == 2 || (face != 3 && v >= 11 + (int)(4 * h3(u, bx + bz, 3)) - 1)) out = shade(hex(0xf1f5fb), 0.95f + 0.08f * n);
        else out = shade(hex(0x6f4d34), k);
        return true;
    case DIRT: out = shade(hex(0x7a5636), k); return true;
    case MUD: out = shade(hex(0x5a3a24), k); return true;
    case STONE: out = shade(hex(0x7d7d86), 0.85f + 0.3f * n2 * block); return true;
    case COBBLE: out = shade(hex(0x8a8884), 0.6f + 0.75f * h3(u / 4, v / 4, bx + by * 3 + bz * 7)); return true;
    case SNOW: out = shade(hex(0xf2f6fc), 0.95f + 0.08f * n); return true;
    case DRY: out = shade(face == 2 ? hex(0xb0813c) : hex(0x8c5c30), k); return true;
    case MOSS: out = shade(hex(0x587a2c), k * (n > 0.86f ? 1.25f : 1.0f)); return true;
    case SPRUCE:
        out = shade(hex(0x2c4d33), k * (0.75f + 0.5f * n2));
        if (face == 2 && h3(bx, by, bz) < S.cloudShade.x * 0) out = hex(0xffffff);
        return n > 0.16f;
    case JLEAF: out = shade(hex(0x447f22), k * (0.7f + 0.65f * n2)); return n > 0.20f;
    case GLOWLEAF: out = shade(hex(0x8cc63a), k * (0.75f + 0.55f * n2)); emit = 0.02f; return n > 0.24f;
    case AZALEA:
        out = shade(hex(0x568c2c), k * (0.75f + 0.5f * n2));
        if (h3(u / 3, v / 3, bx * 7 + by + bz * 13) > 0.83f) out = shade(hex(0xe47ac8), 0.9f + 0.2f * n);
        return n > 0.15f;
    case VINE: out = shade(hex(0x35611f), k); return h3(u / 2, v / 3, bx * 5 + by * 11 + bz) > 0.55f;
    case REDLEAF: out = shade(hex(0xa9251c), k * (0.7f + 0.6f * n2)); return n > 0.30f;
    case ORANGELEAF: out = shade(hex(0xd8661b), k * (0.75f + 0.5f * n2)); return n > 0.30f;
    case YELLOWLEAF: out = shade(hex(0xdca428), k * (0.75f + 0.5f * n2)); return n > 0.30f;
    case SPRUCELOG: out = shade(hex(0x4a3320), k * (0.75f + 0.5f * h3(u / 2, 0, bx + bz))); return true;
    case JLOG: out = shade(hex(0x5d4a1f), k * (0.75f + 0.5f * h3(u / 3, v / 7, by))); return true;
    case BIRCH:
        out = shade(hex(0xd9d6cc), 0.92f + 0.14f * n);
        if (h3(u / 4, v / 2, by * 5 + bx) > 0.8f) out = shade(hex(0x3b3a35), k);
        return true;
    case LOG:
    case CAMPLOG: {
        bool end = face == 0 || face == 1;
        if (end) {
            float r = hypotf(u - 7.5f, v - 7.5f);
            out = r > 6.3f ? shade(hex(0x5b3d20), k) : shade(hex(0xb98a50), ((int)r % 2 ? 0.86f : 1.04f) * (0.94f + 0.12f * n));
        } else out = shade(hex(0x6a4624), k * (0.72f + 0.55f * h3(0, v / 2, bx)));
        if (b == CAMPLOG && face != 3 && h3(u / 2, v / 2, bx + bz) > 0.7f) { out = hex(0xff7a18); emit = 1.4f; }
        return true;
    }
    case PLANKS: {
        out = shade(hex(0xb4853f), 0.9f + 0.2f * n);
        if (v % 4 == 0) out = shade(hex(0x6b4c24), k);
        if ((u + (v / 4) * 5) % 16 == 0) out = shade(hex(0x6b4c24), k);
        return true;
    }
    case DARKWOOD: out = shade(hex(0x5a3218), 0.85f + 0.3f * n); if (v % 4 == 0) out = out * 0.55f; return true;
    case POST: out = shade(hex(0x7a4a24), k); return true;
    case RED: out = shade(hex(0xb02a22), 0.9f + 0.2f * n); if (v % 8 == 0 || (u + v / 8 * 4) % 8 == 0) out = out * 0.6f; return true;
    case LANTERN: {
        bool frame = u < 2 || u > 13 || v < 2 || v > 12;
        out = frame ? hex(0x2b2b33) : hex(0xffc25a);
        emit = frame ? 0 : 4.0f;
        return true;
    }
    case BAMBOO: {
        out = shade(hex(0x579420), 0.85f + 0.25f * n);
        int ring = (v + (bx * 5 + bz * 3)) % 16;
        if (ring == 0) out = shade(hex(0x3c6b18), k);
        else if (ring == 1 || ring == 15) out = shade(hex(0x9cd048), 0.95f);
        if (u % 6 == 0) out = out * 0.75f;
        emit = 0.006f;
        return true;
    }
    case WATER: out = S.waterDeep; return true;
    case FIRE: {
        float cx = fabsf(u - 7.5f);
        float lim = 8.0f - v * 0.45f + 2.5f * (h3(u / 2, v / 2, bx + bz) - 0.5f);
        if (cx > lim || v > 14) return false;
        float t = clampf(v / 14.0f + cx / 14.0f, 0, 1);
        out = mix(hex(0xfff3b0), hex(0xff5a10), t);
        emit = 5.0f - 3.0f * t;
        return true;
    }
    case BERRY: {
        float r = hypotf(u - 7.5f, (v - 5.5f) * 1.15f);
        if (r > 7.4f + 2 * (h3(u / 2, v / 2, bx) - 0.5f) || h3(u, v, bx + bz) < 0.22f) return false;
        out = shade(hex(0x2f6a34), 0.8f + 0.45f * n);
        if (h3(u / 2, v / 2, bx * 3 + bz) > 0.84f) { out = hex(0xd3202a); emit = 0.06f; }
        return true;
    }
    case WHEAT: {
        int stalk = (u + (int)(2 * h3(v / 5, bx, bz))) % 3;
        float tall = 9 + 7 * h3(u / 3, bx, bz);
        if (stalk != 0 && !(v > tall - 5 && stalk == 1)) return false;
        if (v > tall) return false;
        out = v > tall - 5 ? shade(hex(0xc89a34), 0.8f + 0.4f * n) : shade(hex(0x8f7026), 0.7f + 0.35f * n);
        return true;
    }
    case TALLGRASS:
    case FERN: {
        int blade = (u + (v > 6 ? v / 6 : 0)) % 3;
        float tall = 5 + 10 * h3(u / 2, bx, bz);
        if (blade != 0 || v > tall) return false;
        out = shade(b == FERN ? hex(0x4c8a2a) : hex(0x86a83a), 0.75f + 0.5f * n);
        return true;
    }
    default: out = V(1, 0, 1); return true;
    }
}

// ---------------- tracing ----------------
struct Hit {
    float t;
    int x, y, z, face; // face: 0 -x/-z end, see normals
    V n, albedo;
    float emit;
    uint8_t b;
};

static bool boxInside(V o, V d, int x, int y, int z, V lo, V hi, float &t, V &n) {
    float tmin = 0, tmax = 1e9f;
    int axis = 0;
    float os[3] = {o.x - x, o.y - y, o.z - z}, ds[3] = {d.x, d.y, d.z};
    float l[3] = {lo.x, lo.y, lo.z}, h[3] = {hi.x, hi.y, hi.z};
    for (int i = 0; i < 3; i++) {
        float inv = 1.0f / (ds[i] == 0 ? 1e-9f : ds[i]);
        float a = (l[i] - os[i]) * inv, b = (h[i] - os[i]) * inv;
        if (a > b) std::swap(a, b);
        if (a > tmin) { tmin = a; axis = i; }
        tmax = std::min(tmax, b);
        if (tmin > tmax) return false;
    }
    t = tmin;
    n = axis == 0 ? V(d.x > 0 ? -1 : 1, 0, 0) : axis == 1 ? V(0, d.y > 0 ? -1 : 1, 0) : V(0, 0, d.z > 0 ? -1 : 1);
    return true;
}

static void uvOf(V p, V n, int &u, int &v, int &face) {
    float fx = p.x - floorf(p.x - n.x * 0.001f), fy = p.y - floorf(p.y - n.y * 0.001f), fz = p.z - floorf(p.z - n.z * 0.001f);
    float a, b;
    if (n.x != 0) { a = fz; b = fy; face = 0; }
    else if (n.y != 0) { a = fx; b = fz; face = n.y > 0 ? 2 : 3; }
    else { a = fx; b = fy; face = 4; }
    u = std::clamp((int)(a * 16), 0, 15);
    v = std::clamp((int)(b * 16), 0, 15);
}

static bool trace(V o, V d, float maxT, Hit &hit, bool shadow, bool skipWater = false) {
    int x = (int)floorf(o.x), y = (int)floorf(o.y), z = (int)floorf(o.z);
    int sx = d.x > 0 ? 1 : -1, sy = d.y > 0 ? 1 : -1, sz = d.z > 0 ? 1 : -1;
    float ix = fabsf(1.0f / (d.x == 0 ? 1e-9f : d.x)), iy = fabsf(1.0f / (d.y == 0 ? 1e-9f : d.y)), iz = fabsf(1.0f / (d.z == 0 ? 1e-9f : d.z));
    float tx = (d.x > 0 ? x + 1 - o.x : o.x - x) * ix, ty = (d.y > 0 ? y + 1 - o.y : o.y - y) * iy, tz = (d.z > 0 ? z + 1 - o.z : o.z - z) * iz;
    float t = 0;
    V n(0, 1, 0);
    int leaves = 0;
    while (t < maxT) {
        if (tx < ty && tx < tz) { t = tx; tx += ix; x += sx; n = V(-sx, 0, 0); }
        else if (ty < tz) { t = ty; ty += iy; y += sy; n = V(0, -sy, 0); }
        else { t = tz; tz += iz; z += sz; n = V(0, 0, -sz); }
        if (t > maxT) return false;
        if (x < 0 || z < 0 || x >= W || z >= D || y < 0 || (y >= H && d.y > 0)) return false;
        uint8_t b = get(x, y, z);
        if (!b) continue;
        if (b == WATER && (shadow || skipWater)) continue;
        if (isSprite(b)) {
            if (shadow && b != BERRY) continue;
            // two crossed planes through the block
            float best = 1e9f;
            V bc;
            float be = 0;
            for (int plane = 0; plane < 2; plane++) {
                V pn = plane == 0 ? norm(V(1, 0, -1)) : norm(V(1, 0, 1));
                V c(x + 0.5f, y + 0.5f, z + 0.5f);
                float den = dot(d, pn);
                if (fabsf(den) < 1e-5f) continue;
                float tp = dot(c - o, pn) / den;
                if (tp <= 0 || tp > best) continue;
                V p = o + d * tp;
                float lx = p.x - x, ly = p.y - y, lz = p.z - z;
                if (lx < 0 || lx > 1 || ly < 0 || ly > 1 || lz < 0 || lz > 1) continue;
                V col;
                float em;
                if (!texel(b, 4, std::min(15, (int)(lx * 16)), std::min(15, (int)(ly * 16)), x, y, z, col, em)) continue;
                best = tp;
                bc = col;
                be = em;
            }
            if (best < 1e8f) {
                if (shadow && b == FIRE) continue;
                hit = {best, x, y, z, 4, V(0, 1, 0), bc, be, b};
                return true;
            }
            continue;
        }
        float th = t;
        V nh = n;
        if (b == BAMBOO || b == POST || b == LANTERN) {
            V lo, hi;
            if (b == BAMBOO) {
                float ox = 0.2f + 0.6f * h3(x, 1, z), oz = 0.2f + 0.6f * h3(x, 2, z);
                lo = V(ox - 0.15f, 0, oz - 0.15f);
                hi = V(ox + 0.15f, 1, oz + 0.15f);
            } else if (b == POST) { lo = V(0.34f, 0, 0.34f); hi = V(0.66f, 1, 0.66f); }
            else { lo = V(0.25f, 0.05f, 0.25f); hi = V(0.75f, 0.68f, 0.75f); }
            if (!boxInside(o, d, x, y, z, lo, hi, th, nh)) continue;
            if (shadow && b == LANTERN) continue;
        }
        if (shadow) {
            if (isLeaf(b)) {
                // foliage lets a little light through
                if (++leaves < 4) continue;
            }
            hit.t = th;
            return true;
        }
        V p = o + d * (th + 0.0005f);
        int u, v, face;
        uvOf(o + d * th, nh, u, v, face);
        if (b == BAMBOO) v = std::clamp((int)((p.y - floorf(p.y)) * 16), 0, 15);
        V col;
        float em;
        if (!texel(b, face, u, v, x, y, z, col, em)) continue;
        hit = {th, x, y, z, face, nh, col, em, b};
        return true;
    }
    return false;
}

static bool solidForAO(int x, int y, int z) {
    uint8_t b = get(x, y, z);
    return b && !isSprite(b) && b != BAMBOO && b != POST && b != LANTERN && b != WATER && b != VINE;
}

static float ambientOcclusion(const Hit &h, V p) {
    V n = h.n;
    int bx = h.x + (int)n.x, by = h.y + (int)n.y, bz = h.z + (int)n.z;
    int ax[3], ay[3];
    ax[0] = ax[1] = ax[2] = ay[0] = ay[1] = ay[2] = 0;
    int i1 = n.x != 0 ? 1 : 0, i2 = n.z != 0 ? 1 : 2;
    ax[i1] = 1;
    ay[i2] = 1;
    float ps[3] = {p.x - h.x, p.y - h.y, p.z - h.z};
    float fu = clampf(ps[i1], 0, 1), fv = clampf(ps[i2], 0, 1);
    auto corner = [&](int du, int dv) {
        bool s1 = solidForAO(bx + ax[0] * du, by + ax[1] * du, bz + ax[2] * du);
        bool s2 = solidForAO(bx + ay[0] * dv, by + ay[1] * dv, bz + ay[2] * dv);
        bool c = solidForAO(bx + ax[0] * du + ay[0] * dv, by + ax[1] * du + ay[1] * dv, bz + ax[2] * du + ay[2] * dv);
        int k = s1 && s2 ? 3 : s1 + s2 + c;
        return 1.0f - 0.2f * k;
    };
    float a = corner(-1, -1) * (1 - fu) + corner(1, -1) * fu;
    float b = corner(-1, 1) * (1 - fu) + corner(1, 1) * fu;
    return a * (1 - fv) + b * fv;
}

// ---------------- sky ----------------
static V sky(V d, bool disc) {
    float up = d.y;
    V c = up < 0.16f ? mix(S.skyLow, S.skyMid, smooth(-0.02f, 0.16f, up)) : mix(S.skyMid, S.skyTop, smooth(0.16f, 0.55f, up));
    float s = std::max(0.0f, dot(d, S.rayDir));
    c = c + S.sunGlow * (powf(s, 6) * 0.55f + powf(s, 40) * 0.9f);
    if (up > 0.0f) {
        // soft high clouds, stretched sideways
        float k = 1.0f / (up + 0.12f);
        float px = d.x * k, pz = d.z * k;
        float n = fbm(px * 1.3f + fbm(px * 0.6f, pz * 2.0f) * 1.5f, pz * 3.2f, 6);
        float m = smooth(0.50f - 0.14f * S.cloudAmount, 0.78f, n) * smooth(0.0f, 0.09f, up);
        float lit = fbm(px * 2.1f + 3, pz * 4.0f, 4);
        V cc = mix(S.cloudShade, S.cloud, smooth(0.32f, 0.62f, lit)) + S.sunGlow * powf(s, 8) * 0.8f;
        c = mix(c, cc, m * 0.92f);
    }
    if (disc && s > 0.9992f) c = c + S.sunGlow * 6.0f;
    return c;
}

static V fogColor(V d) {
    V flat = norm(V(d.x, std::max(d.y, 0.03f), d.z));
    float s = std::max(0.0f, dot(flat, S.rayDir));
    return S.fog + S.sunGlow * (powf(s, 5) * 0.4f);
}

static V shadeHit(const Hit &h, V o, V d) {
    V p = o + d * h.t;
    V n = h.n;
    bool sprite = isSprite(h.b);
    float ao = sprite ? 0.55f + 0.45f * clampf(p.y - h.y, 0, 1) : ambientOcclusion(h, p);
    float ndl = sprite ? 0.55f : std::max(0.0f, dot(n, S.sunDir));
    float vis = 1;
    V start = p + (sprite ? V(0, 0, 0) : n * 0.02f);
    if (ndl > 0 || isLeaf(h.b)) {
        Hit sh;
        if (trace(start + S.sunDir * 0.05f, S.sunDir, 260, sh, true)) vis = 0;
    }
    float upness = clampf(n.y * 0.5f + 0.5f, 0, 1);
    V amb = mix(S.ambSide, S.ambUp, upness) * (ao * ao * 0.85f + 0.15f);
    if (n.x != 0 && !sprite) amb = amb * 0.82f;
    V light = amb + S.sunCol * (ndl * vis * (0.55f + 0.45f * ao));
    if (isLeaf(h.b) || sprite || h.b == BAMBOO) {
        float through = powf(std::max(0.0f, dot(d, S.rayDir)), 3.0f);
        light = light + S.sunCol * (vis * (0.07f + 0.40f * through));
    }
    for (const Light &L : S.lights) {
        V to = L.p - p;
        float dist = sqrtf(dot(to, to));
        if (dist > L.r) continue;
        V dir = to * (1.0f / (dist + 1e-4f));
        float lam = sprite ? 0.7f : std::max(0.0f, dot(n, dir)) * 0.85f + 0.15f;
        float fall = powf(1 - dist / L.r, 2) / (1 + dist * dist * 0.04f);
        Hit sh;
        if (dist > 1.4f && trace(start, dir, dist - 0.9f, sh, true)) fall *= 0.12f;
        light = light + L.c * (lam * fall);
    }
    V c = h.albedo * light + h.albedo * h.emit;
    return c;
}

static V waterNormal(V p, float dist) {
    float e = 0.12f;
    auto wave = [](float x, float z) {
        return fbm(x * 0.35f, z * 0.9f, 4) * 0.55f + fbm(x * 1.4f + 5, z * 2.3f, 3) * 0.12f;
    };
    float a = wave(p.x, p.z), bx = wave(p.x + e, p.z), bz = wave(p.x, p.z + e);
    float amp = 0.55f / (1 + dist * 0.02f);
    return norm(V(-(bx - a) / e * amp, 1, -(bz - a) / e * amp));
}

static V radiance(V o, V d, float &depth, bool primary) {
    Hit h;
    if (!trace(o, d, 1400, h, false, !primary && false)) {
        depth = 1e5f;
        return sky(d, true);
    }
    depth = h.t;
    V c;
    V p = o + d * h.t;
    if (h.b == WATER && h.n.y > 0) {
        V n = waterNormal(p, h.t);
        V r = d - n * (2 * dot(d, n));
        if (r.y < 0.02f) r.y = 0.02f;
        r = norm(r);
        V start = V(p.x, floorf(p.y - 0.001f) + 1.02f, p.z);
        Hit rh;
        V refl;
        if (trace(start, r, 700, rh, false, true)) {
            V rc = shadeHit(rh, start, r);
            float f = 1 - exp(-std::max(0.0f, rh.t + h.t - S.fogStart) * S.fogDensity);
            refl = mix(rc, fogColor(r), f);
        } else refl = sky(r, true);
        float fres = 0.22f + 0.78f * powf(1 - std::max(0.0f, -dot(d, n)), 4.0f);
        c = mix(S.waterDeep, refl * 0.92f, clampf(fres, 0, 1));
    } else c = shadeHit(h, o, d);
    float f = 1 - exp(-std::max(0.0f, h.t - S.fogStart) * S.fogDensity);
    return mix(c, fogColor(d), f);
}

// ---------------- building ----------------
static void column(int x, int z, int h, uint8_t top, uint8_t under, uint8_t deep) {
    for (int y = 0; y <= h && y < H; y++) put(x, y, z, y == h ? top : y > h - 4 ? under : deep);
    G(x, z) = h;
}

static void spruce(int x, int y, int z, int tall, bool snow) {
    for (int i = 0; i < tall; i++) put(x, y + i, z, SPRUCELOG);
    int base = y + 2;
    for (int ly = base; ly <= y + tall + 1; ly++) {
        float t = (float)(ly - base) / (y + tall + 1 - base);
        int r = (int)roundf((1 - t) * tall * 0.30f + 0.4f);
        if ((ly - base) % 2 == 1) r = std::max(0, r - 1);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (abs(dx) + abs(dz) > r + (r > 2 ? r / 2 : 0)) continue;
                soft(x + dx, ly, z + dz, SPRUCE);
                if (snow && (abs(dx) == r || abs(dz) == r || ly > y + tall - 1) && h3(x + dx, ly, z + dz) < 0.34f) soft(x + dx, ly + 1, z + dz, SNOW);
            }
    }
    soft(x, y + tall + 2, z, SPRUCE);
}

static void blob(int cx, int cy, int cz, float rx, float ry, float rz, uint8_t b, float holes = 0.1f) {
    for (int x = (int)(cx - rx); x <= cx + rx; x++)
        for (int y = (int)(cy - ry); y <= cy + ry; y++)
            for (int z = (int)(cz - rz); z <= cz + rz; z++) {
                float d = powf((x - cx) / rx, 2) + powf((y - cy) / ry, 2) + powf((z - cz) / rz, 2);
                if (d <= 1.0f && h3(x, y, z) > holes * d * 2) soft(x, y, z, b);
            }
}

static void roundTree(int x, int y, int z, int tall, float r, uint8_t trunk, uint8_t leaf) {
    for (int i = 0; i < tall; i++) put(x, y + i, z, trunk);
    blob(x, y + tall, z, r, r * 0.8f, r, leaf, 0.34f);
    for (int i = 0; i < 3; i++) {
        int dx = (int)((h3(x, i, z) - 0.5f) * r * 1.6f), dz = (int)((h3(z, i, x) - 0.5f) * r * 1.6f);
        blob(x + dx, y + tall - (int)(r * 0.5f) + (int)(h3(x + i, z, 3) * r), z + dz, r * 0.62f, r * 0.55f, r * 0.62f, leaf, 0.25f);
    }
}

// ---------------- scenes ----------------
static void snowPeaks() {
    const int cx = 256;
    for (int z = 0; z < D; z++)
        for (int x = 0; x < W; x++) {
            float dx = x - cx;
            // near meadow, a dip, a lit ridge, then the mountains
            float h = 30 + 3.0f * fbm(x * 0.06f, z * 0.06f);
            h += 9 * smooth(10, 34, fabsf(dx)) * smooth(20, 60, (float)z) * (1 - smooth(70, 120, (float)z));
            h -= 12 * smooth(44, 80, (float)z) * (1 - smooth(90, 150, (float)z));
            float ridge = smooth(96, 190, (float)z) * (1 - smooth(215, 290, (float)z));
            h += ridge * (10 + 34 * fbm(x * 0.022f, z * 0.02f) + 16 * fbm(x * 0.09f, z * 0.09f) - 16);
            float far = smooth(330, 520, (float)z);
            float r = 1 - fabsf(2 * fbm(x * 0.0105f, z * 0.012f) - 1);
            h += far * (r * r * 74 - 6 + 14 * fbm(x * 0.05f, z * 0.05f));
            auto peak = [&](float px, float pz, float tall, float wide) {
                float d = hypotf((x - px) * 1.0f, (z - pz) * 0.8f) / wide;
                d += 0.35f * (fbm(x * 0.07f, z * 0.07f) - 0.5f);
                if (d < 1) h = std::max(h, 40 + tall * powf(1 - d, 1.25f) + 9 * fbm(x * 0.11f, z * 0.11f));
            };
            peak(cx + 40, 470, 118, 96);
            peak(cx - 30, 505, 96, 76);
            peak(cx - 150, 450, 84, 90);
            peak(cx + 185, 500, 92, 96);
            int hi = (int)h;
            uint8_t top, under = DIRT, deep = STONE;
            float patch = fbm(x * 0.09f + 40, z * 0.09f);
            if (z > 300) {
                float rock = fbm(x * 0.06f + 9, z * 0.06f);
                top = hi > 52 ? (rock > 0.66f ? STONE : SNOW) : (patch > 0.5f ? SNOWGRASS : DRY);
                under = STONE;
            } else if (z > 96) {
                top = hi > 62 - 6 * patch * 2 + 4 ? SNOWGRASS : (patch > 0.64f ? STONE : DRY);
                under = DRY;
            } else {
                top = patch > 0.47f || fabsf(dx) > 17 ? SNOWGRASS : (patch > 0.34f ? DIRT : GRASS);
            }
            column(x, z, hi, top, under, deep);
        }
    // forests
    for (int i = 0; i < 2600; i++) {
        int x = (int)(h3(i, 1, 1) * W), z = 100 + (int)(h3(i, 2, 1) * 170);
        if (fbm(x * 0.03f, z * 0.03f) > 0.56f && z > 125) spruce(x, G(x, z) + 1, z, 5 + (int)(h3(i, 3, 1) * 6), h3(i, 4, 1) > 0.35f);
    }
    for (int i = 0; i < 900; i++) {
        int x = (int)(h3(i, 1, 2) * W), z = 330 + (int)(h3(i, 2, 2) * 150);
        if (G(x, z) < 60) spruce(x, G(x, z) + 1, z, 5 + (int)(h3(i, 3, 2) * 4), true);
    }
    for (int i = 0; i < 260; i++) {
        int x = cx - 90 + (int)(h3(i, 1, 12) * 180), z = 105 + (int)(h3(i, 2, 12) * 70);
        if (fbm(x * 0.05f, z * 0.05f) > 0.5f) spruce(x, G(x, z) + 1, z, 4 + (int)(h3(i, 3, 12) * 4), h3(i, 4, 12) > 0.6f);
    }
    // the frame: big spruces left and right
    struct T { int x, z, t; };
    for (T t : {T{-22, 34, 17}, T{-31, 45, 20}, T{-16, 52, 11}, T{23, 36, 16}, T{32, 47, 21}, T{17, 56, 10}, T{-27, 24, 9}, T{26, 25, 8}, T{40, 62, 15}, T{-42, 66, 16}})
        spruce(cx + t.x, G(cx + t.x, t.z) + 1, t.z, t.t, true);
    // camp
    int gz = 25, gy = G(cx, gz);
    for (int x = cx - 6; x <= cx + 6; x++)
        for (int z = 16; z <= 33; z++) {
            for (int y = gy + 1; y < gy + 8; y++) put(x, y, z, AIR);
            float q = fbm(x * 0.23f, z * 0.23f) + 0.12f * h3(x, 0, z);
            if (hypotf(x - cx, (z - gz) * 0.8f) < 3.6f + 1.5f * fbm(x * 0.5f, z * 0.5f)) q = 0.5f + 0.2f * h3(x / 2, 3, z / 2);
            column(x, z, gy, q > 0.62f ? MUD : (q > 0.44f ? DIRT : (q > 0.36f ? GRASS : SNOWGRASS)), DIRT, STONE);
        }
    put(cx, gy + 1, gz, CAMPLOG);
    put(cx, gy + 2, gz, FIRE);
    for (int k : {-1, 1}) { put(cx + k, gy + 1, gz, LOG); }
    put(cx, gy + 1, gz + 1, COBBLE);
    put(cx - 4, gy + 1, gz + 2, LOG); put(cx - 3, gy + 1, gz + 2, LOG); put(cx - 4, gy + 2, gz + 2, LOG);
    put(cx - 4, gy + 1, gz + 4, PLANKS); put(cx - 5, gy + 1, gz + 3, LOG);
    // berry bushes
    for (int i = 0; i < 110; i++) {
        int x = cx - 15 + (int)(h3(i, 5, 5) * 31), z = 9 + (int)(h3(i, 6, 5) * 27);
        if (abs(x - cx) < 5 && z > 14 && z < 32) continue;
        if (!get(x, G(x, z) + 1, z)) put(x, G(x, z) + 1, z, h3(i, 7, 5) > 0.3f ? BERRY : TALLGRASS);
    }
    const int spots[6][2] = {{3, 22}, {5, 27}, {-6, 20}, {4, 18}, {-3, 17}, {7, 31}};
    for (const auto &p : spots)
        put(cx + p[0], G(cx + p[0], p[1]) + 1, p[1], BERRY);

    S.cam = V(cx + 0.5f, gy + 8.6f, 4.5f);
    S.pitch = -1.5f;
    S.fov = 76;
    S.sunDir = norm(V(-0.82f, 0.34f, 0.18f));
    S.rayDir = norm(V(-0.66f, 0.10f, 0.72f));
    S.sunCol = hex(0xffa95c) * 4.2f;
    S.ambUp = hex(0x7f8ee0) * 0.75f;
    S.ambSide = hex(0x80668c) * 0.5f;
    S.skyTop = hex(0x7a78d0);
    S.skyMid = hex(0xd9a2d8);
    S.skyLow = hex(0xffc489) * 1.45f;
    S.sunGlow = hex(0xffa040) * 1.35f;
    S.cloud = hex(0xffc9d2) * 1.2f;
    S.cloudShade = hex(0x9a80c4);
    S.cloudAmount = 0.8f;
    S.fog = hex(0xc8a2c8) * 0.95f;
    S.fogDensity = 0.0012f;
    S.fogStart = 110;
    S.exposure = 0.82f;
    S.saturation = 1.22f;
    S.lights = {{V(cx + 0.5f, gy + 2.6f, gz + 0.5f), hex(0xff8a2a) * 9.0f, 15}};
    S.focus = 26;
    S.aperture = 150;
    S.maxBlur = 11;
    S.rays = 0.35f;
    S.embers = {V(cx + 0.5f, gy + 3.0f, gz + 0.5f)};
}

static void autumn() {
    const int cx = 256;
    for (int z = 0; z < D; z++)
        for (int x = 0; x < W; x++) {
            float h = 30 + 1.2f * fbm(x * 0.05f, z * 0.05f);
            float bank = smooth(40, 56, z + 8 * fbm(x * 0.05f, 2.0f) - 4);
            h += bank * (5 + 9 * fbm(x * 0.03f, z * 0.03f));
            h += smooth(90, 200, (float)z) * 20 * fbm(x * 0.015f + 3, z * 0.015f);
            int hi = (int)h;
            float p = fbm(x * 0.12f, z * 0.12f);
            uint8_t top = bank > 0.05f ? (bank < 0.6f ? (p > 0.5f ? COBBLE : STONE) : (p > 0.56f ? MOSS : GRASS)) : DRY;
            column(x, z, hi, top, bank > 0.05f && bank < 0.9f ? STONE : DIRT, STONE);
        }
    // wheat
    for (int z = 6; z < 44; z++)
        for (int x = cx - 60; x < cx + 60; x++)
            if (G(x, z) <= 32 && h3(x, 9, z) > 0.04f) soft(x, G(x, z) + 1, z, WHEAT);
    const uint8_t leaves[] = {REDLEAF, REDLEAF, ORANGELEAF, ORANGELEAF, YELLOWLEAF};
    struct T { int x, z, t; float r; uint8_t l; };
    for (T t : {T{-24, 58, 17, 7.5f, REDLEAF}, T{-6, 66, 19, 8.5f, REDLEAF}, T{14, 60, 15, 6.5f, ORANGELEAF}, T{27, 70, 21, 9, REDLEAF},
                T{-38, 74, 15, 8, ORANGELEAF}, T{40, 56, 12, 6, YELLOWLEAF}, T{4, 84, 18, 8, YELLOWLEAF}, T{-33, 48, 8, 4.5f, YELLOWLEAF}})
        roundTree(cx + t.x, G(cx + t.x, t.z) + 1, t.z, t.t, t.r, BIRCH, t.l);
    for (int i = 0; i < 900; i++) {
        int x = (int)(h3(i, 1, 3) * W), z = 82 + (int)(h3(i, 2, 3) * 220);
        roundTree(x, G(x, z) + 1, z, 7 + (int)(h3(i, 3, 3) * 9), 3.5f + 3.5f * h3(i, 4, 3), h3(i, 5, 3) > 0.5f ? BIRCH : SPRUCELOG, leaves[hu(i, 6, 3) % 5]);
    }
    for (int i = 0; i < 260; i++) {
        int x = cx - 60 + (int)(h3(i, 1, 4) * 120), z = 46 + (int)(h3(i, 2, 4) * 26);
        if (G(x, z) > 31) {
            if (h3(i, 3, 4) > 0.75f) blob(x, G(x, z) + 1, z, 2.0f, 1.4f, 2.0f, leaves[hu(i, 4, 4) % 5], 0.2f);
            else soft(x, G(x, z) + 1, z, TALLGRASS);
        }
    }
    // a hay wagon waiting in the field
    int ox = cx + 1, oz = 27, oy = G(ox, oz) + 1;
    for (int x = -1; x < 11; x++)
        for (int z = -2; z < 6; z++)
            for (int y = 0; y < 8; y++) put(ox + x, oy + y, oz + z, AIR);
    auto box = [&](int x0, int y0, int z0, int x1, int y1, int z1, uint8_t b) {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) put(ox + x, oy + y, oz + z, b);
    };
    for (int wx : {1, 7})
        for (int wz : {0, 3}) { box(wx - 1, 0, wz, wx + 1, 0, wz, DARKWOOD); box(wx, 1, wz, wx, 1, wz, DARKWOOD); put(ox + wx, oy, oz + wz, POST); }
    box(0, 1, 1, 8, 1, 2, DARKWOOD);
    box(0, 2, 0, 8, 2, 3, RED);
    box(0, 3, 0, 8, 3, 0, RED);
    box(0, 3, 3, 8, 3, 3, RED);
    box(0, 3, 1, 0, 3, 2, RED);
    box(8, 3, 1, 8, 3, 2, RED);
    box(1, 3, 1, 7, 3, 2, DRY);
    box(2, 4, 1, 6, 4, 2, DRY);
    box(3, 5, 1, 4, 5, 1, DRY);
    box(-3, 1, 1, -1, 1, 1, PLANKS);
    put(ox + 9, oy + 2, oz + 1, POST); put(ox + 9, oy + 3, oz + 1, LANTERN);

    S.cam = V(cx - 1.5f, 36.6f, 8.5f);
    S.pitch = 6.5f;
    S.fov = 74;
    S.exposure = 0.74f;
    S.saturation = 1.12f;
    S.sunDir = norm(V(-0.72f, 0.5f, -0.34f));
    S.rayDir = norm(V(-0.62f, 0.36f, 0.7f));
    S.sunCol = hex(0xffc888) * 3.1f;
    S.ambUp = hex(0xc4bcec) * 0.8f;
    S.ambSide = hex(0xb48a82) * 0.62f;
    S.skyTop = hex(0x7f9ce0);
    S.skyMid = hex(0xf1cfd2);
    S.skyLow = hex(0xffe6c0) * 1.3f;
    S.sunGlow = hex(0xffd08a) * 0.9f;
    S.cloud = hex(0xfff0e4) * 1.15f;
    S.cloudShade = hex(0xc7a8c4);
    S.cloudAmount = 0.6f;
    S.fog = hex(0xf0c4ac) * 0.95f;
    S.fogDensity = 0.0045f;
    S.fogStart = 40;
    S.lights = {{V(ox + 9.5f, oy + 3.4f, oz + 1.5f), hex(0xffa640) * 3.0f, 7}};
    S.focus = 23;
    S.aperture = 250;
    S.maxBlur = 15;
    S.rays = 0.45f;
}

static void bamboo() {
    const int cx = 256;
    for (int z = 0; z < D; z++)
        for (int x = 0; x < W; x++) {
            float dx = x - cx - 3 * sinf(z * 0.07f);
            float h = 30 + 4 * fbm(x * 0.08f, z * 0.08f) - 2 + smooth(4, 16, fabsf(dx)) * 4 * fbm(x * 0.04f + 8, z * 0.04f);
            float p = fbm(x * 0.14f + 3, z * 0.14f);
            column(x, z, (int)h, p > 0.56f ? MUD : (p > 0.44f ? GRASS : MOSS), DIRT, STONE);
        }
    for (int i = 0; i < 2100; i++) {
        int x = cx - 62 + (int)(h3(i, 1, 6) * 124), z = 10 + (int)(h3(i, 2, 6) * 150);
        float dx = x - cx - 3 * sinf(z * 0.07f);
        float lane = z < 70 ? 4.5f : 2.0f;
        if (fabsf(dx) < lane && h3(i, 9, 6) > 0.05f) continue;
        if (fbm(x * 0.09f, z * 0.09f) < 0.40f) continue;
        int gy = G(x, z) + 1, tall = 14 + (int)(h3(i, 3, 6) * 30);
        for (int k = 0; k < tall; k++) put(x, gy + k, z, BAMBOO);
        for (int k = 5; k < tall; k++)
            if (h3(x, k, z) > 0.80f) {
                int lx = (int)(h3(k, x, z) * 3) - 1, lz = (int)(h3(z, k, x) * 3) - 1;
                soft(x + lx, gy + k, z + lz, h3(x, z, k) > 0.5f ? GLOWLEAF : JLEAF);
            }
        blob(x, gy + tall, z, 1.6f, 2.4f, 1.6f, GLOWLEAF, 0.3f);
    }
    // foliage on the floor
    for (int i = 0; i < 2600; i++) {
        int x = cx - 45 + (int)(h3(i, 1, 7) * 90), z = 7 + (int)(h3(i, 2, 7) * 110);
        int gy = G(x, z) + 1;
        float dx = x - cx - 3 * sinf(z * 0.07f);
        float k = h3(i, 3, 7);
        if (k > 0.91f && fabsf(dx) > 4) blob(x, gy, z, 1.8f + h3(i, 4, 7) * 1.5f, 1.3f, 1.8f, k > 0.975f ? AZALEA : JLEAF, 0.25f);
        else soft(x, gy, z, k > 0.5f ? FERN : TALLGRASS);
    }
    // the flowering bush in the middle, and hanging leaves overhead
    blob(cx + 1, 40, 38, 5.5f, 4.5f, 4, GLOWLEAF, 0.2f);
    blob(cx - 1, 44, 37, 3.5f, 3.0f, 3, AZALEA, 0.2f);
    blob(cx + 3, 37, 36, 3.0f, 2.5f, 3, JLEAF, 0.2f);
    for (int k = 30; k < 58; k++) put(cx + 2, k, 41, JLOG);
    blob(cx - 14, G(cx - 14, 24) + 4, 24, 4.5f, 3.5f, 4, JLEAF, 0.3f);
    blob(cx - 11, G(cx - 11, 17) + 2, 17, 3.2f, 2.6f, 3, GLOWLEAF, 0.3f);
    blob(cx + 13, G(cx + 13, 22) + 2, 22, 4.0f, 2.5f, 4, JLEAF, 0.3f);
    for (int i = 0; i < 90; i++) {
        int x = cx - 30 + (int)(h3(i, 1, 8) * 60), z = 24 + (int)(h3(i, 2, 8) * 60);
        int top = 52 + (int)(h3(i, 3, 8) * 16);
        if (abs(x - cx) < 4) top += 6;
        int len = 3 + (int)(h3(i, 4, 8) * 9);
        blob(x, top, z, 3, 1.6f, 3, JLEAF, 0.3f);
        for (int k = 1; k < len; k++) soft(x, top - k, z, VINE);
    }
    for (int i = 0; i < 2; i++) {
        int x = cx + (i ? 9 : -10), z = i ? 34 : 29;
        for (int k = G(x, z); k < 80; k++) put(x, k, z, BAMBOO);
    }
    S.cam = V(cx + 0.5f, 39.5f, 5.5f);
    S.pitch = 1.5f;
    S.fov = 72;
    S.sunDir = norm(V(-0.45f, 0.82f, -0.30f));
    S.rayDir = norm(V(-0.20f, 0.42f, 0.88f));
    S.sunCol = hex(0xffe58a) * 3.4f;
    S.ambUp = hex(0x88c088) * 0.55f;
    S.ambSide = hex(0x40683c) * 0.55f;
    S.skyTop = hex(0x9fd0ee);
    S.skyMid = hex(0xd8efd0);
    S.skyLow = hex(0xfff2b4) * 1.2f;
    S.sunGlow = hex(0xfff0a0) * 1.0f;
    S.cloud = hex(0xffffff);
    S.cloudShade = hex(0xd8e8d8);
    S.cloudAmount = 0.4f;
    S.fog = hex(0x74902c) * 0.8f;
    S.fogDensity = 0.0085f;
    S.fogStart = 16;
    S.exposure = 0.7f;
    S.saturation = 1.18f;
    S.focus = 32;
    S.aperture = 190;
    S.maxBlur = 12;
    S.rays = 0.42f;
}

static void lake() {
    const int cx = 256, level = 30;
    for (int z = 0; z < D; z++)
        for (int x = 0; x < W; x++) {
            float dx = x - cx;
            float shore = 118 - 46 * smooth(16, 75, fabsf(dx)) - 40 * smooth(60, 100, fabsf(dx)) + 16 * (fbm(x * 0.035f, 1.0f) - 0.5f);
            float land = smooth(shore - 4, shore + 6, z + 10 * fbm(x * 0.07f, z * 0.07f) - 5);
            float h = level - 5 + land * (7 + 8 * fbm(x * 0.04f, z * 0.04f) + smooth(130, 230, (float)z) * 34 * fbm(x * 0.017f + 2, z * 0.017f));
            h += smooth(190, 240, (float)z) * 22 * smooth(20, 110, -dx) * fbm(x * 0.03f, z * 0.03f);
            int hi = (int)h;
            float p = fbm(x * 0.11f, z * 0.11f);
            uint8_t top = hi <= level ? MUD : (hi > level + 22 && p > 0.45f ? DRY : (p > 0.55f ? MOSS : GRASS));
            column(x, z, hi, top, hi > level + 22 ? DRY : DIRT, STONE);
            for (int y = hi + 1; y <= level; y++) put(x, y, z, WATER);
        }
    // jungle on the far shore
    for (int i = 0; i < 5200; i++) {
        int x = (int)(h3(i, 1, 9) * W), z = 66 + (int)(h3(i, 2, 9) * 230);
        if (G(x, z) <= level) continue;
        bool giant = h3(i, 3, 9) > 0.975f && z > 100;
        if (giant) {
            int tall = 18 + (int)(h3(i, 4, 9) * 12);
            for (int k = 0; k < tall; k++) put(x, G(x, z) + 1 + k, z, JLOG);
            int ty = G(x, z) + tall;
            blob(x, ty + 1, z, 6, 2.5f, 6, JLEAF, 0.2f);
            blob(x + 2, ty - 5, z, 3, 1.6f, 3, JLEAF, 0.3f);
            for (int k = 0; k < 8; k++) soft(x - 4, ty - 1 - k, z, VINE);
        } else if (h3(i, 5, 9) > 0.45f) roundTree(x, G(x, z) + 1, z, 3 + (int)(h3(i, 6, 9) * 5), 2.4f + 2.6f * h3(i, 7, 9), JLOG, JLEAF);
        else blob(x, G(x, z) + 1, z, 2.6f, 2.0f, 2.6f, JLEAF, 0.2f);
    }
    // dock with a lantern on the left
    for (int x = cx - 24; x <= cx - 8; x++)
        for (int z = 22; z <= 27; z++) put(x, level + 1, z, PLANKS);
    for (int x = cx - 24; x <= cx - 8; x += 4)
        for (int z : {22, 27}) { put(x, level, z, POST); put(x, level + 2, z, POST); }
    for (int x = cx - 24; x <= cx - 9; x++) { if (x % 2 == 0) put(x, level + 2, 27, POST); }
    for (int k = 2; k <= 5; k++) { put(cx - 12, level + k, 27, POST); put(cx - 8, level + k, 27, POST); }
    for (int x = cx - 12; x <= cx - 8; x++) put(x, level + 6, 27, DARKWOOD);
    put(cx - 10, level + 5, 27, LANTERN);
    // framing trees close by
    for (int k = level - 2; k < level + 30; k++) { put(cx + 22, k, 24, JLOG); put(cx - 25, k, 20, JLOG); }
    blob(cx - 22, level + 20, 24, 8, 4.5f, 6, JLEAF, 0.3f);
    blob(cx - 27, level + 12, 26, 6, 4.0f, 5, JLEAF, 0.3f);
    blob(cx + 21, level + 20, 27, 8, 4.5f, 6, JLEAF, 0.3f);
    blob(cx + 17, level + 1, 17, 5, 3.0f, 3, JLEAF, 0.3f);
    blob(cx + 22, level + 5, 22, 4, 5.0f, 3, JLEAF, 0.3f);
    for (int i = 0; i < 60; i++) {
        bool left = h3(i, 1, 10) > 0.5f;
        int x = left ? cx - 25 + (int)(h3(i, 2, 10) * 11) : cx + 15 + (int)(h3(i, 2, 10) * 9);
        int z = 22 + (int)(h3(i, 3, 10) * 6);
        int top = level + 19;
        int len = 2 + (int)(h3(i, 4, 10) * (left ? 7 : 14));
        for (int k = 0; k < len; k++) soft(x, top - k, z, VINE);
    }
    S.cam = V(cx + 0.5f, level + 6.6f, 3.5f);
    S.pitch = 1.0f;
    S.fov = 76;
    S.sunDir = norm(V(0.75f, 0.36f, -0.42f));
    S.rayDir = norm(V(0.30f, 0.14f, 0.94f));
    S.sunCol = hex(0xffb27c) * 3.0f;
    S.ambUp = hex(0x9288d8) * 0.68f;
    S.ambSide = hex(0x705478) * 0.5f;
    S.skyTop = hex(0x6a72cc);
    S.skyMid = hex(0xd8a8e0);
    S.skyLow = hex(0xffc4bc) * 1.2f;
    S.sunGlow = hex(0xffa0a0) * 0.75f;
    S.cloud = hex(0xffc4dc) * 1.15f;
    S.cloudShade = hex(0x9078c8);
    S.cloudAmount = 0.9f;
    S.fog = hex(0xc088b4) * 0.8f;
    S.exposure = 0.78f;
    S.saturation = 1.2f;
    S.fogDensity = 0.0034f;
    S.fogStart = 55;
    S.waterDeep = hex(0x2c2440);
    S.lights = {{V(cx - 9.5f, level + 5.2f, 26.6f), hex(0xffa640) * 7.0f, 11}};
    S.focus = 34;
    S.aperture = 170;
    S.maxBlur = 11;
    S.rays = 0.25f;
}

// ---------------- render and finish ----------------
int main(int argc, char **argv) {
    std::string which = argv[1];
    int width = atoi(argv[2]), height = atoi(argv[3]);
    const char *out = argv[4];
    if (which == "snow") snowPeaks();
    else if (which == "autumn") autumn();
    else if (which == "bamboo") bamboo();
    else lake();

    float tanx = tanf(S.fov * 0.5f * (float)M_PI / 180);
    float tany = tanx * height / width;
    float pr = S.pitch * (float)M_PI / 180;
    V fwd(0, sinf(pr), cosf(pr)), up(0, cosf(pr), -sinf(pr)), right(1, 0, 0);

    vector<V> img((size_t)width * height);
    vector<float> dep((size_t)width * height);
#pragma omp parallel for schedule(dynamic, 4)
    for (int j = 0; j < height; j++)
        for (int i = 0; i < width; i++) {
            V sum(0, 0, 0);
            float near = 1e9f;
            for (int s = 0; s < 4; s++) {
                float px = (i + 0.25f + 0.5f * (s % 2)) / width * 2 - 1;
                float py = 1 - (j + 0.25f + 0.5f * (s / 2)) / height * 2;
                V d = norm(fwd + right * (px * tanx) + up * (py * tany));
                float depth;
                V c = radiance(S.cam, d, depth, true);
                sum = sum + c;
                near = std::min(near, depth);
            }
            img[(size_t)j * width + i] = sum * 0.25f;
            dep[(size_t)j * width + i] = near;
        }

    // depth of field: each pixel gathers from a disc, respecting how blurred its neighbours are
    float scale = width / 1600.0f;
    auto coc = [&](float d) { return clampf(fabsf(1.0f / S.focus - 1.0f / std::max(d, 0.5f)) * S.aperture, 0, S.maxBlur) * scale; };
    vector<V> dof((size_t)width * height);
    float maxR = S.maxBlur * scale;
#pragma omp parallel for schedule(dynamic, 4)
    for (int j = 0; j < height; j++)
        for (int i = 0; i < width; i++) {
            size_t at = (size_t)j * width + i;
            float centre = coc(dep[at]);
            V sum = img[at];
            float weight = 1;
            const int N = 90;
            float spin = h3(i, j, 5) * 6.28f;
            for (int k = 0; k < N; k++) {
                float r = sqrtf((k + 0.5f) / N) * maxR;
                float a = k * 2.39996f + spin * 0.15f;
                int x = std::clamp((int)lroundf(i + cosf(a) * r), 0, width - 1);
                int y = std::clamp((int)lroundf(j + sinf(a) * r), 0, height - 1);
                size_t o = (size_t)y * width + x;
                float other = coc(dep[o]);
                if (dep[o] > dep[at]) other = std::min(other, centre * 1.5f);
                float w = smooth(r - 1.0f, r + 1.0f, other);
                sum = sum + img[o] * w;
                weight += w;
            }
            dof[at] = sum * (1.0f / weight);
        }

    // bloom and light shafts from a small copy
    int sw = width / 4, sh = height / 4;
    vector<V> bright((size_t)sw * sh), bloom((size_t)sw * sh), shafts((size_t)sw * sh), skymask((size_t)sw * sh);
    for (int j = 0; j < sh; j++)
        for (int i = 0; i < sw; i++) {
            V s(0, 0, 0), m(0, 0, 0);
            for (int y = 0; y < 4; y++)
                for (int x = 0; x < 4; x++) {
                    size_t o = (size_t)(j * 4 + y) * width + i * 4 + x;
                    V c = dof[o];
                    float l = c.x * 0.3f + c.y * 0.6f + c.z * 0.1f;
                    s = s + c * smooth(0.55f, 1.6f, l);
                    if (dep[o] > 9e4f) m = m + c;
                    else if (S.fogDensity > 0.008f && dep[o] > 70) m = m + c * 1.2f;
                }
            bright[(size_t)j * sw + i] = s * (1.0f / 16);
            skymask[(size_t)j * sw + i] = m * (1.0f / 16);
        }
    auto blur = [&](vector<V> &src, int radius) {
        vector<V> tmp(src.size());
        for (int pass = 0; pass < 2; pass++) {
            for (int j = 0; j < sh; j++)
                for (int i = 0; i < sw; i++) {
                    V s(0, 0, 0);
                    float t = 0;
                    for (int k = -radius; k <= radius; k++) {
                        float w = radius + 1 - abs(k);
                        s = s + src[(size_t)j * sw + std::clamp(i + k, 0, sw - 1)] * w;
                        t += w;
                    }
                    tmp[(size_t)j * sw + i] = s * (1 / t);
                }
            for (int j = 0; j < sh; j++)
                for (int i = 0; i < sw; i++) {
                    V s(0, 0, 0);
                    float t = 0;
                    for (int k = -radius; k <= radius; k++) {
                        float w = radius + 1 - abs(k);
                        s = s + tmp[(size_t)std::clamp(j + k, 0, sh - 1) * sw + i] * w;
                        t += w;
                    }
                    src[(size_t)j * sw + i] = s * (1 / t);
                }
        }
    };
    bloom = bright;
    blur(bloom, std::max(1, sw / 45));
    float rz = dot(S.rayDir, fwd);
    float sunx = (dot(S.rayDir, right) / rz / tanx + 1) * 0.5f * sw;
    float suny = (1 - dot(S.rayDir, up) / rz / tany) * 0.5f * sh;
    for (int j = 0; j < sh; j++)
        for (int i = 0; i < sw; i++) {
            V s(0, 0, 0);
            const int N = 80;
            float decay = 1, total = 0;
            float jit = h3(i, j, 11);
            for (int k = 0; k < N; k++) {
                float t = (k + jit) / N * 0.85f;
                int x = std::clamp((int)(i + (sunx - i) * t), 0, sw - 1);
                int y = std::clamp((int)(j + (suny - j) * t), 0, sh - 1);
                s = s + skymask[(size_t)y * sw + x] * decay;
                total += decay;
                decay *= 0.975f;
            }
            shafts[(size_t)j * sw + i] = s * (1 / total);
        }
    blur(shafts, 2);

    auto sample = [&](vector<V> &src, float x, float y) {
        x = clampf(x / 4 - 0.5f, 0, sw - 1.001f);
        y = clampf(y / 4 - 0.5f, 0, sh - 1.001f);
        int xi = (int)x, yi = (int)y;
        float xf = x - xi, yf = y - yi;
        V a = mix(src[(size_t)yi * sw + xi], src[(size_t)yi * sw + xi + 1], xf);
        V b = mix(src[(size_t)(yi + 1) * sw + xi], src[(size_t)(yi + 1) * sw + xi + 1], xf);
        return mix(a, b, yf);
    };

    FILE *f = fopen(out, "wb");
    fprintf(f, "P6\n%d %d\n255\n", width, height);
    V shaftTint = S.sunGlow;
    float m = std::max(shaftTint.x, std::max(shaftTint.y, shaftTint.z));
    shaftTint = shaftTint * (1 / m);
    for (int j = 0; j < height; j++)
        for (int i = 0; i < width; i++) {
            V c = dof[(size_t)j * width + i];
            c = c + sample(bloom, i, j) * 0.45f;
            c = c + sample(shafts, i, j) * shaftTint * S.rays;
            float u = (float)i / width - 0.5f, v = (float)j / height - 0.5f;
            c = c * (S.exposure * (1.0f - 0.45f * (u * u + v * v)));
            auto tone = [](float x) { return clampf((x * (2.51f * x + 0.03f)) / (x * (2.43f * x + 0.59f) + 0.14f), 0, 1); };
            c = V(tone(c.x * 0.82f), tone(c.y * 0.82f), tone(c.z * 0.82f));
            float l = c.x * 0.2126f + c.y * 0.7152f + c.z * 0.0722f;
            c = mix(V(l, l, l), c, S.saturation);
            float g = 1 / 2.2f;
            float dither = (h3(i, j, 21) - 0.5f) / 255.0f;
            unsigned char px[3];
            float vals[3] = {c.x, c.y, c.z};
            for (int k = 0; k < 3; k++) px[k] = (unsigned char)clampf((powf(clampf(vals[k], 0, 1), g) + dither) * 255.0f + 0.5f, 0, 255);
            fwrite(px, 1, 3, f);
        }
    fclose(f);
    return 0;
}
