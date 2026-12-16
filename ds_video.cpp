// ds_video.cpp - Mapeo de bancos de VRAM, motor 2D (fondos de tiles + sprites) y composicion con el 3D.
// Soporta: fondos de tiles, afines, extendidos (mapa de 16 bits, bitmap 256 colores y color directo), sprites normales y afines,
// mezcla alfa / fundidos (BLDCNT), brillo maestro. NO implementado: ventanas, mosaico, paletas extendidas, captura de pantalla.
#include "ds_system.h"
#include <chrono>
#include <algorithm>
#include <cstring>

namespace nds {

void Console::rebuild_vram_map() {
    std::memset(map_bga_, 0, sizeof map_bga_); std::memset(map_obja_, 0, sizeof map_obja_); std::memset(map_bgb_, 0, sizeof map_bgb_);
    std::memset(map_objb_, 0, sizeof map_objb_); std::memset(map_lcdc_, 0, sizeof map_lcdc_); std::memset(map_tex_, 0, sizeof map_tex_);
    std::memset(map_texpal_, 0, sizeof map_texpal_);
    x_bga_[0] = x_bga_[1] = x_bgb_[0] = x_bgb_[1] = nullptr; x_obja_ = x_objb_ = nullptr;
    static const uint32_t size[9] = {0x20000, 0x20000, 0x20000, 0x20000, 0x10000, 0x4000, 0x4000, 0x8000, 0x4000};
    static const uint32_t off[9] = {0, 0x20000, 0x40000, 0x60000, 0x80000, 0x90000, 0x94000, 0x98000, 0xA0000};
    for (int b = 0; b < 9; b++) {
        uint8_t cnt = io[0][b < 7 ? 0x240 + b : 0x240 + b + 1];                // A-G: 0x240-0x246; H, I: 0x248, 0x249
        vramcnt_[b] = cnt;
        if (!(cnt & 0x80)) continue;
        int mst = cnt & 7, o = (cnt >> 3) & 3; uint8_t* base = vram + off[b]; int pages = size[b] >> 14;
        auto put = [&](uint8_t** arr, int len, int first) { for (int p = 0; p < pages; p++) if (first + p >= 0 && first + p < len) arr[first + p] = base + p * 0x4000; };
        if (b == 4 && mst == 4) { x_bga_[0] = base; x_bga_[1] = base + 0x4000; }                // E como paleta extendida de fondos A
        if ((b == 5 || b == 6) && mst == 4) x_bga_[o & 1] = base;                                  // F/G: ranuras 0-1 o 2-3
        if ((b == 5 || b == 6) && mst == 5) x_obja_ = base;                                        // F/G como paleta extendida de objetos A
        if (b == 7 && mst == 2) { x_bgb_[0] = base; x_bgb_[1] = base + 0x4000; }                   // H: paleta extendida de fondos B
        if (b == 8 && mst == 3) x_objb_ = base;                                                    // I: paleta extendida de objetos B
        int fg = (o & 1) + (o >> 1) * 4;                                       // posicion de los bancos pequenos F/G
        switch (b) {
        case 0: case 1: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bga_, 32, o * 8); else if (mst == 2) put(map_obja_, 16, (o & 1) * 8); else if (mst == 3) put(map_tex_, 32, o * 8); break;
        case 2: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bga_, 32, o * 8); else if (mst == 3) put(map_tex_, 32, o * 8); else if (mst == 4) put(map_bgb_, 8, 0); break;
        case 3: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bga_, 32, o * 8); else if (mst == 3) put(map_tex_, 32, o * 8); else if (mst == 4) put(map_objb_, 8, 0); break;
        case 4: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bga_, 32, 0); else if (mst == 2) put(map_obja_, 16, 0); else if (mst == 3) put(map_texpal_, 6, 0); break;
        case 5: case 6: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bga_, 32, fg); else if (mst == 2) put(map_obja_, 16, fg); else if (mst == 3) put(map_texpal_, 6, fg); break;
        case 7: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bgb_, 8, 0); break;
        default: if (mst == 0) put(map_lcdc_, 41, off[b] >> 14); else if (mst == 1) put(map_bgb_, 8, 2); else if (mst == 2) put(map_objb_, 8, 0); break;
        }
    }
    for (int i = 0; i < 32; i++) tex_cpages_[i] = map_tex_[i];
    for (int i = 0; i < 6; i++) pal_cpages_[i] = map_texpal_[i];
    gpu3d.set_mem(tex_cpages_, pal_cpages_);
}

static uint32_t g_lut[32768]; static bool g_lut_ok = false;
static inline uint32_t abgr_calc(uint32_t c555);
static inline uint32_t abgr(uint32_t c555) {
    if (!g_lut_ok) { for (uint32_t i = 0; i < 32768; i++) g_lut[i] = abgr_calc(i); g_lut_ok = true; }
    return g_lut[c555 & 0x7FFF];
}
static inline uint32_t abgr_calc(uint32_t c555) {
    uint32_t r = c555 & 31, g = (c555 >> 5) & 31, b = (c555 >> 10) & 31;
    return 0xFF000000u | (((b << 3) | (b >> 2)) << 16) | (((g << 3) | (g >> 2)) << 8) | ((r << 3) | (r >> 2));
}

void Console::render_engine(int eng, std::vector<uint32_t>& out, bool gfx_only) {
    const int N = gfx_scale, W = 256 * N, H = 192 * N;
    out.assign((size_t)W * H, 0xFF000000u);
    auto io16 = [&](uint32_t o) -> uint32_t { return io[0][o] | (io[0][o + 1] << 8); };
    auto io32 = [&](uint32_t o) -> uint32_t { return io16(o) | (io16(o + 2) << 16); };
    uint32_t base = eng ? 0x1000 : 0, dispcnt = io32(base);
    int dmode = eng ? (dispcnt >> 16) & 1 : (dispcnt >> 16) & 3;
    if (gfx_only) dmode = 1;
    auto fill = [&](uint32_t c) { std::fill(out.begin(), out.end(), c); };
    if (!gfx_only && ((dispcnt & 0x80) || dmode == 0)) { fill(0xFFFFFFFFu); return; }
    if (dmode == 2 && !eng) {                                                    // visualizar un banco de VRAM tal cual
        const uint8_t* bank = vram + ((dispcnt >> 18) & 3) * 0x20000;
        for (int Y = 0; Y < H; Y++) for (int X = 0; X < W; X++) { uint32_t o = ((Y / N) * 256 + X / N) * 2; out[(size_t)Y * W + X] = abgr(bank[o] | (bank[o + 1] << 8)); }
        uint32_t br = io16(base + 0x6C); int bm2 = (br >> 14) & 3, bf2 = std::min<uint32_t>(16, br & 31);
        if (bm2 == 1 || bm2 == 2) for (auto& px : out) {
            uint32_t r = px & 255, g = (px >> 8) & 255, b = (px >> 16) & 255;
            if (bm2 == 1) { r += (255 - r) * bf2 / 16; g += (255 - g) * bf2 / 16; b += (255 - b) * bf2 / 16; } else { r -= r * bf2 / 16; g -= g * bf2 / 16; b -= b * bf2 / 16; }
            px = 0xFF000000u | (b << 16) | (g << 8) | r; }
        return;
    }
    if (dmode == 3) { return; }                                                  // FIFO de memoria principal: sin soporte (negro)

    auto pal16 = [&](uint32_t o) -> uint32_t { return pal[(eng * 0x400 + o) & 0x7FF] | (pal[((eng * 0x400 + o) & 0x7FF) + 1] << 8); };
    uint8_t** bgmap = eng ? map_bgb_ : map_bga_; int bgpages = eng ? 8 : 32;
    uint8_t** objmap = eng ? map_objb_ : map_obja_; int objpages = eng ? 8 : 16;
    static std::vector<uint8_t> flat_bg, flat_obj;                               // copia lineal de la VRAM mapeada (paginas ausentes = ceros)
    const uint32_t bgsz = (uint32_t)bgpages * 0x4000, objsz = (uint32_t)objpages * 0x4000;
    auto flatten = [](std::vector<uint8_t>& dst, uint8_t** map, int pages) {
        dst.resize((size_t)pages * 0x4000);
        for (int p = 0; p < pages; p++) { if (map[p]) std::memcpy(&dst[(size_t)p * 0x4000], map[p], 0x4000); else std::memset(&dst[(size_t)p * 0x4000], 0, 0x4000); } };
    if (dispcnt & 0x1F00) flatten(flat_bg, bgmap, bgpages);
    if (dispcnt & 0x1000) flatten(flat_obj, objmap, objpages);
    auto bg8 = [&](uint32_t a) -> uint32_t { return a < bgsz ? flat_bg[a] : 0u; };
    auto obj8 = [&](uint32_t a) -> uint32_t { return a < objsz ? flat_obj[a] : 0u; };
    auto bg16 = [&](uint32_t a) { return bg8(a) | (bg8(a + 1) << 8); };

    // Paletas extendidas (DISPCNT bit 30 = fondos, bit 31 = objetos): los fondos de 256 colores y los sprites de 256 colores
    // eligen su paleta entre 16 bancos de 256 colores guardados en la VRAM, no en la paleta normal.
    const bool extbg = dispcnt & (1u << 30), extobj = dispcnt & (1u << 31);
    auto ext_bg = [&](uint32_t slot, uint32_t bank, uint32_t idx) -> uint32_t {
        uint32_t a = slot * 0x2000 + bank * 0x200 + idx * 2; uint8_t* pg = (eng ? x_bgb_ : x_bga_)[(a >> 14) & 1];
        return pg ? (uint32_t)(pg[a & 0x3FFF] | (pg[(a & 0x3FFF) + 1] << 8)) : 0u; };
    auto ext_obj = [&](uint32_t bank, uint32_t idx) -> uint32_t {
        uint32_t a = bank * 0x200 + idx * 2; uint8_t* pg = eng ? x_objb_ : x_obja_;
        return (pg && a < 0x2000) ? (uint32_t)(pg[a] | (pg[a + 1] << 8)) : 0u; };

    const int mode = dispcnt & 7;
    bool bg0_3d = !eng && (dispcnt & 8) && (dispcnt & 0x100);
    // tipo de cada fondo segun el modo: 0 = tiles, 1 = afin (mapa de 8 bits), 2 = extendido (mapa de 16 bits o bitmap), 3 = no soportado
    static const int8_t kind[7][4] = {{0, 0, 0, 0}, {0, 0, 0, 1}, {0, 0, 1, 1}, {0, 0, 0, 2}, {0, 0, 1, 2}, {0, 0, 2, 2}, {0, 3, 3, 3}};
    static std::vector<int32_t> bgc[4]; int bgprio[4]; bool bgdraw[4] = {false, false, false, false};
    for (int b = 0; b < 4; b++) {
        uint32_t cnt = io16(base + 8 + 2 * b); bgprio[b] = cnt & 3;
        if (!(dispcnt & (0x100 << b))) { bgprio[b] = 9; continue; }
        if (b == 0 && bg0_3d) continue;
        int k = kind[mode > 6 ? 6 : mode][b];
        if (k == 3) { unsupported_bg++; bgprio[b] = 9; continue; }
        bgc[b].assign(256 * 192, -1); bgdraw[b] = true;                         // solo las capas que realmente se dibujan
        uint32_t cb = ((cnt >> 2) & 15) * 0x4000 + (eng ? 0 : ((dispcnt >> 24) & 7) * 0x10000);
        uint32_t sb = ((cnt >> 8) & 31) * 0x800 + (eng ? 0 : ((dispcnt >> 27) & 7) * 0x10000);
        int sz = (cnt >> 14) & 3;
        if (k == 0) {                                                            // ---- fondo de tiles ----
            bool c256 = cnt & 0x80;
            uint32_t hof = io16(base + 0x10 + 4 * b) & 0x1FF, vof = io16(base + 0x12 + 4 * b) & 0x1FF;
            uint32_t wm = (sz & 1) ? 511 : 255, hm = (sz & 2) ? 511 : 255;
            for (int y = 0; y < 192; y++) {
                uint32_t py = (y + vof) & hm; int curcol = -1; uint32_t ent = 0, tile = 0;
                for (int x = 0; x < 256; x++) {
                    uint32_t px = (x + hof) & wm; int col = (int)(px >> 3);
                    if (col != curcol) {                                         // nueva casilla del mapa
                        curcol = col; uint32_t blk = (px >> 8) + (py >> 8) * ((sz & 1) ? 2 : 1);
                        ent = bg16(sb + blk * 0x800 + (((py & 255) >> 3) * 32 + ((px & 255) >> 3)) * 2); tile = ent & 0x3FF;
                    }
                    uint32_t ix = px & 7, iy = py & 7; if (ent & 0x400) ix = 7 - ix; if (ent & 0x800) iy = 7 - iy;
                    if (c256) { uint32_t idx = bg8(cb + tile * 64 + iy * 8 + ix); if (idx) bgc[b][y * 256 + x] = extbg ? ext_bg(b + ((b < 2 && (cnt & 0x2000)) ? 2 : 0), ent >> 12, idx) : pal16(idx * 2); }
                    else { uint32_t by = bg8(cb + tile * 32 + iy * 4 + (ix >> 1)); uint32_t idx = (ix & 1) ? by >> 4 : by & 15; if (idx) bgc[b][y * 256 + x] = pal16(((ent >> 12) * 16 + idx) * 2); }
                }
            }
        } else {                                                                 // ---- fondo afin / extendido / bitmap (BG2 y BG3) ----
            uint32_t rb = base + (b == 2 ? 0x20 : 0x30);
            int32_t pa = (int16_t)io16(rb), pb = (int16_t)io16(rb + 2), pc = (int16_t)io16(rb + 4), pd = (int16_t)io16(rb + 6);
            int64_t X0 = (int32_t)(io32(rb + 8) << 4) >> 4, Y0 = (int32_t)(io32(rb + 12) << 4) >> 4;   // 28 bits con signo (20.8)
            bool wrap = cnt & 0x2000, bitmap = (k == 2) && (cnt & 4), direct = bitmap && (cnt & 0x80), tile16 = (k == 2) && !bitmap;
            int dimw, dimh;
            if (bitmap) { static const int bw[4] = {128, 256, 512, 512}, bh[4] = {128, 256, 256, 512}; dimw = bw[sz]; dimh = bh[sz]; }
            else dimw = dimh = 128 << sz;
            uint32_t bmbase = ((cnt >> 8) & 31) * 0x4000;
            int64_t lastKey = -1; uint32_t lastEnt = 0;                                // cache de la ultima casilla del mapa leida
            for (int y = 0; y < 192; y++) {
                int64_t bx = X0 + (int64_t)y * pb, by = Y0 + (int64_t)y * pd;
                for (int x = 0; x < 256; x++) {
                    int64_t px = (bx + (int64_t)x * pa) >> 8, py = (by + (int64_t)x * pc) >> 8;
                    if (px < 0 || py < 0 || px >= dimw || py >= dimh) { if (!wrap) continue; px &= dimw - 1; py &= dimh - 1; }
                    if (direct) { uint32_t c = bg16(bmbase + (uint32_t)(py * dimw + px) * 2); if (c & 0x8000) bgc[b][y * 256 + x] = (int32_t)(c & 0x7FFF); }
                    else if (bitmap) { uint32_t idx = bg8(bmbase + (uint32_t)(py * dimw + px)); if (idx) bgc[b][y * 256 + x] = pal16(idx * 2); }
                    else {
                        uint32_t tw = dimw >> 3, ix = px & 7, iy = py & 7, tile, pbank = 0;
                        if (tile16) { int64_t key = (py >> 3) * tw + (px >> 3); if (key != lastKey) { lastKey = key; lastEnt = bg16(sb + (uint32_t)(key * 2)); } uint32_t ent = lastEnt; tile = ent & 0x3FF; pbank = ent >> 12; if (ent & 0x400) ix = 7 - ix; if (ent & 0x800) iy = 7 - iy; }
                        else tile = bg8(sb + (uint32_t)((py >> 3) * tw + (px >> 3)));
                        uint32_t idx = bg8(cb + tile * 64 + iy * 8 + ix); if (idx) bgc[b][y * 256 + x] = (extbg && tile16) ? ext_bg(b, pbank, idx) : pal16(idx * 2);
                    }
                }
            }
        }
    }
    // ---- sprites (normales y afines) ----
    bool anysemi = false;
    static std::vector<int32_t> objc; static std::vector<uint8_t> objp, objsemi; 
    if (dispcnt & 0x1000) {
        objc.assign(256 * 192, -1); objp.assign(256 * 192, 9); objsemi.assign(256 * 192, 0);
        const uint8_t* oam_ = oam + eng * 0x400; bool one_d = dispcnt & 0x10; uint32_t bnd = (dispcnt >> 20) & 3;
        static const int dims[3][4][2] = {{{8, 8}, {16, 16}, {32, 32}, {64, 64}}, {{16, 8}, {32, 8}, {32, 16}, {64, 32}}, {{8, 16}, {8, 32}, {16, 32}, {32, 64}}};
        auto oam16 = [&](int off) -> int32_t { return (int16_t)(oam_[off] | (oam_[off + 1] << 8)); };
        for (int i = 0; i < 128; i++) {
            uint32_t a0 = oam_[i * 8] | (oam_[i * 8 + 1] << 8), a1 = oam_[i * 8 + 2] | (oam_[i * 8 + 3] << 8), a2 = oam_[i * 8 + 4] | (oam_[i * 8 + 5] << 8);
            bool affine = a0 & 0x100, dbl = affine && (a0 & 0x200);
            if (!affine && (a0 & 0x200)) continue;                               // desactivado
            uint32_t omode = (a0 >> 10) & 3; if (omode == 2) continue;   // ventana de objetos: sin soporte
            uint32_t shape = a0 >> 14; if (shape == 3) continue;
            int w = dims[shape][a1 >> 14][0], h = dims[shape][a1 >> 14][1];
            int bw = dbl ? w * 2 : w, bh = dbl ? h * 2 : h;                      // caja que ocupa en pantalla
            int sy = a0 & 0xFF, sx = a1 & 0x1FF; if (sx >= 256) sx -= 512;
            bool c256 = a0 & 0x2000, hf = !affine && (a1 & 0x1000), vf = !affine && (a1 & 0x2000);
            uint32_t tileno = a2 & 0x3FF, prio = (a2 >> 10) & 3, pb_ = a2 >> 12;
            int32_t pa = 0x100, pbm = 0, pc = 0, pd = 0x100;
            if (affine) { int g = (a1 >> 9) & 31; pa = oam16(g * 32 + 6); pbm = oam16(g * 32 + 14); pc = oam16(g * 32 + 22); pd = oam16(g * 32 + 30); }
            for (int ly = 0; ly < bh; ly++) {
                int y = (sy + ly) & 0xFF; if (y >= 192) continue;
                for (int lx = 0; lx < bw; lx++) {
                    int x = sx + lx; if (x < 0 || x >= 256) continue;
                    int tx, ty;
                    if (affine) { int dx = lx - bw / 2, dy = ly - bh / 2; tx = ((pa * dx + pbm * dy) >> 8) + w / 2; ty = ((pc * dx + pd * dy) >> 8) + h / 2; if (tx < 0 || ty < 0 || tx >= w || ty >= h) continue; }
                    else { tx = hf ? w - 1 - lx : lx; ty = vf ? h - 1 - ly : ly; }
                    if (omode == 3) {                                                    // sprite de bitmap: 16 bits por pixel (color directo, bit 15 = opaco)
                        uint32_t addr3;
                        if (dispcnt & 0x40) addr3 = (tileno << (7 + (eng ? 0 : ((dispcnt >> 22) & 1)))) + (uint32_t)(ty * w + tx) * 2;      // mapeo 1D
                        else { uint32_t wide = (dispcnt & 0x20) ? 256 : 128, per = wide >> 3; addr3 = (((tileno / per) * 8 + (uint32_t)ty) * wide + (tileno % per) * 8 + (uint32_t)tx) * 2; }   // mapeo 2D
                        uint32_t px3 = obj8(addr3) | (obj8(addr3 + 1) << 8);
                        if (!(px3 & 0x8000)) continue;
                        size_t p3 = (size_t)y * 256 + x;
                        if (prio < objp[p3]) { objp[p3] = (uint8_t)prio; objc[p3] = (int32_t)(px3 & 0x7FFF); objsemi[p3] = 0; }
                        continue;
                    }
                    int ttx = tx >> 3, tty = ty >> 3, ix = tx & 7, iy = ty & 7;
                    uint32_t addr;
                    if (one_d) addr = (tileno << (5 + bnd)) + (tty * (w >> 3) + ttx) * (c256 ? 64 : 32);
                    else addr = (tileno + tty * 32 + ttx * (c256 ? 2 : 1)) * 32;
                    uint32_t idx;
                    if (c256) idx = obj8(addr + iy * 8 + ix);
                    else { uint32_t by = obj8(addr + iy * 4 + (ix >> 1)); idx = (ix & 1) ? by >> 4 : by & 15; }
                    if (!idx) continue;
                    size_t p = (size_t)y * 256 + x;
                    if (prio < objp[p]) { if (omode == 1) anysemi = true; objp[p] = (uint8_t)prio; objc[p] = (c256 && extobj) ? ext_obj(pb_, idx) : pal16(0x200 + (c256 ? idx : pb_ * 16 + idx) * 2); objsemi[p] = (omode == 1); }
                }
            }
        }
    }
    // ---- composicion: dos capas mas altas por pixel + mezcla alfa / fundidos (BLDCNT) ----
    uint32_t backdrop = pal16(0);
    uint32_t bld = io16(base + 0x50), eff = (bld >> 6) & 3, tgt1 = bld & 0x3F, tgt2 = (bld >> 8) & 0x3F;
    uint32_t balpha = io16(base + 0x52), eva = std::min<uint32_t>(16, balpha & 31), evb = std::min<uint32_t>(16, (balpha >> 8) & 31), evy = std::min<uint32_t>(16, io16(base + 0x54) & 31);
    static std::vector<uint32_t> colpx; static std::vector<uint8_t> wprio, wobj; colpx.resize(256 * 192); wprio.resize(256 * 192); wobj.resize(256 * 192);
    auto mix = [](uint32_t c1, uint32_t c2, uint32_t a, uint32_t b) { uint32_t o = 0; for (int s = 0; s < 15; s += 5) o |= std::min<uint32_t>(31, (((c1 >> s) & 31) * a + ((c2 >> s) & 31) * b) / 16) << s; return o; };
    const int need = (eff == 1 || anysemi) ? 2 : 1;                              // capas que hay que localizar por pixel
    // Fondos dibujados, ordenados una sola vez por prioridad (a igual prioridad, por numero de fondo). El sprite de cada pixel tiene su
    // propia prioridad y va antes que los fondos de su misma prioridad.
    int bl[4], nbl = 0;
    for (int pr = 0; pr < 4; pr++) for (int b = 0; b < 4; b++) if (bgdraw[b] && bgprio[b] == pr) bl[nbl++] = b;
    const bool objon = (dispcnt & 0x1000) != 0;
    for (int p = 0; p < 256 * 192; p++) {
        int ln[2] = {5, 5}; int32_t cc[2] = {(int32_t)backdrop, (int32_t)backdrop}; uint8_t wp = 4, wo = 0; int found = 0;
        int op = 9; bool objpending = false;
        if (objon && objc[p] >= 0) { op = objp[p]; objpending = true; }
        for (int i = 0; i < nbl && found < need; i++) {
            const int b = bl[i];
            if (objpending && op <= bgprio[b]) { if (found == 0) { wp = (uint8_t)op; wo = 1; } ln[found] = 4; cc[found] = objc[p]; found++; objpending = false; if (found == need) break; }
            if (bgc[b][p] >= 0) { if (found == 0) wp = (uint8_t)bgprio[b]; ln[found] = b; cc[found] = bgc[b][p]; found++; }
        }
        if (objpending && found < need) { if (found == 0) { wp = (uint8_t)op; wo = 1; } ln[found] = 4; cc[found] = objc[p]; found++; }
        uint32_t c = (uint32_t)cc[0];
        bool semi = (ln[0] == 4) && objsemi[p];
        if ((semi || (eff == 1 && (tgt1 & (1u << ln[0])))) && (tgt2 & (1u << ln[1])) && ln[0] != ln[1]) c = mix(cc[0], cc[1], eva, evb);
        else if (eff == 2 && (tgt1 & (1u << ln[0]))) { uint32_t o = 0; for (int s = 0; s < 15; s += 5) { uint32_t ch = (c >> s) & 31; o |= (ch + (31 - ch) * evy / 16) << s; } c = o; }
        else if (eff == 3 && (tgt1 & (1u << ln[0]))) { uint32_t o = 0; for (int s = 0; s < 15; s += 5) { uint32_t ch = (c >> s) & 31; o |= (ch - ch * evy / 16) << s; } c = o; }
        colpx[p] = abgr(c); wprio[p] = wp; wobj[p] = wo;
    }
    // ---- salida a resolucion interna, con el 3D como fondo 0 ----
    const std::vector<uint32_t>* f3 = nullptr; int p3 = 9;
    if (bg0_3d && gpu3d.scale() == N) { f3 = &gpu3d.frame(); p3 = io16(base + 8) & 3; }
    uint32_t bright = io16(base + 0x6C); int bm = (bright >> 14) & 3, bf = std::min<uint32_t>(16, bright & 31);
    const bool dobr = !gfx_only && (bm == 1 || bm == 2);
    uint8_t btab[256];                                                           // brillo maestro: una tabla por canal en vez de dividir por pixel
    if (dobr) for (int v8 = 0; v8 < 256; v8++) btab[v8] = (uint8_t)(bm == 1 ? v8 + (255 - v8) * bf / 16 : v8 - v8 * bf / 16);
    static std::vector<int> xmap; xmap.resize((size_t)W); for (int X = 0; X < W; X++) xmap[(size_t)X] = X / N;   // sin divisiones en el bucle de pixeles
    for (int Y = 0; Y < H; Y++) {
        const int rowp = (Y / N) * 256; uint32_t* orow = &out[(size_t)Y * W];
        const uint32_t* f3row = f3 ? &(*f3)[(size_t)Y * W] : nullptr;
        for (int X = 0; X < W; X++) {
            const int p = rowp + xmap[(size_t)X]; uint32_t px = colpx[p];
            if (f3row) { uint32_t s = f3row[X];
                if ((s >> 24) && (p3 < wprio[p] || (p3 == wprio[p] && !wobj[p]))) px = 0xFF000000u | ((s & 0xFF) << 16) | (s & 0xFF00) | ((s >> 16) & 0xFF); }
            if (dobr) px = 0xFF000000u | ((uint32_t)btab[(px >> 16) & 255] << 16) | ((uint32_t)btab[(px >> 8) & 255] << 8) | btab[px & 255];
            orow[X] = px;
        }
    }
}

// Captura de pantalla (DISPCAPCNT, 0x04000064): copia la salida del motor A (o solo el 3D) a un banco de VRAM, opcionalmente
// mezclada con otro banco. Los juegos la usan para doble bufer de video y efectos; la imagen capturada se muestra despues
// con el modo "banco de VRAM". El bit 31 se limpia al terminar.
void Console::capture_frame(const std::vector<uint32_t>& gfx) {
    auto rd32 = [&](uint32_t o) -> uint32_t { return io[0][o] | (io[0][o + 1] << 8) | (io[0][o + 2] << 16) | ((uint32_t)io[0][o + 3] << 24); };
    uint32_t cap = rd32(0x64); if (!(cap >> 31)) return;
    const int N = gfx_scale;
    uint32_t eva = std::min<uint32_t>(16, cap & 31), evb = std::min<uint32_t>(16, (cap >> 8) & 31);
    uint32_t wbank = (cap >> 16) & 3, woff = ((cap >> 18) & 3) * 0x8000, size = (cap >> 20) & 3, roff = ((cap >> 26) & 3) * 0x8000, mode = (cap >> 29) & 3;
    bool only3d = (cap >> 24) & 1, fifo = (cap >> 25) & 1;
    int w = size == 0 ? 128 : 256, h = size == 0 ? 128 : size == 1 ? 64 : size == 2 ? 128 : 192;
    uint32_t rbank = (rd32(0) >> 18) & 3;
    uint8_t* dst = vram + wbank * 0x20000; const uint8_t* src = vram + rbank * 0x20000;
    const std::vector<uint32_t>* f3 = (only3d && gpu3d.scale() == N) ? &gpu3d.frame() : nullptr;
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        uint32_t a = 0;                                                            // fuente A en RGB555
        if (only3d) { if (f3) { uint32_t s = (*f3)[(size_t)(y * N) * (256 * N) + (size_t)(x * N)]; if (s >> 24) a = (((s >> 16) & 0xFF) >> 3) | ((((s >> 8) & 0xFF) >> 3) << 5) | (((s & 0xFF) >> 3) << 10); } }
        else { uint32_t s = gfx[(size_t)(y * N) * (256 * N) + (size_t)(x * N)]; a = ((s & 0xFF) >> 3) | ((((s >> 8) & 0xFF) >> 3) << 5) | ((((s >> 16) & 0xFF) >> 3) << 10); }
        uint32_t b = 0;                                                            // fuente B: banco de VRAM (la FIFO de memoria principal no esta soportada)
        if (!fifo) { uint32_t o = (roff + (uint32_t)(y * 256 + x) * 2) & 0x1FFFF; b = src[o] | (src[o + 1] << 8); }
        uint32_t r;
        if (mode == 0) r = a; else if (mode == 1) r = b;
        else { r = 0; for (int s = 0; s < 15; s += 5) r |= std::min<uint32_t>(31, (((a >> s) & 31) * eva + ((b >> s) & 31) * evb) / 16) << s; }
        uint32_t o = (woff + (uint32_t)(y * w + x) * 2) & 0x1FFFF; r |= 0x8000;
        dst[o] = r & 0xFF; dst[o + 1] = r >> 8;
    }
    io[0][0x67] &= 0x7F;                                                           // captura terminada
}

void Console::render_frame() {
    auto t0 = std::chrono::steady_clock::now();
    render_frame_impl();
    perf_video_ms += std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
}

void Console::render_frame_impl() {
    if (gpu3d.scale() != gfx_scale) gpu3d.set_scale(gfx_scale);
    gpu3d.flush_frame();                                                        // el 3D se dibuja ahora, con las texturas ya subidas
    // Captura ANTES de mostrar: el hardware escribe la linea capturada en la VRAM y el modo "banco de VRAM" la lee en ese mismo
    // fotograma. Los juegos lo usan para el 3D en las dos pantallas: un fotograma se renderiza la escena de arriba y el siguiente la de
    // abajo, cada una se captura a un banco (C o D) y ese banco se muestra de inmediato (si se mostrara el contenido anterior, saldria un
    // fotograma en blanco cada dos).
    if (io[0][0x67] & 0x80) { std::vector<uint32_t> g; render_engine(0, g, true); capture_frame(g); }
    std::vector<uint32_t> a, b; render_engine(0, a); render_engine(1, b);
    bool a_top = io[0][0x305] & 0x80;                                           // POWCNT1 bit 15: motor A en la pantalla superior
    if (a_top) { fb[0].swap(a); fb[1].swap(b); } else { fb[0].swap(b); fb[1].swap(a); }
    if (deflicker) {                                                            // destellos de 30 Hz (imagen que oscila cada fotograma): se mezcla con el anterior, como el LCD
        for (int w = 0; w < 2; w++) {
            std::vector<uint32_t>& cur = fb[w]; double s = 0; int n = 0;
            for (size_t i = 0; i < cur.size(); i += 13) { uint32_t q = cur[i]; s += ((q & 255) + ((q >> 8) & 255) + ((q >> 16) & 255)) / 3.0; n++; }
            double m = n ? s / n : 0, p1 = hist_mean_[w][0], p2 = hist_mean_[w][1];
            bool strobe = p1 >= 0 && p2 >= 0 && std::abs(m - p1) > 30 && std::abs(m - p2) < 14 && prev_fb_[w].size() == cur.size();   // oscila: igual que hace 2 fotogramas, distinto del anterior
            std::vector<uint32_t> keep = cur;
            if (strobe) for (size_t i = 0; i < cur.size(); i++) cur[i] = 0xFF000000u | (((cur[i] & 0xFEFEFEFEu) >> 1) + ((prev_fb_[w][i] & 0xFEFEFEFEu) >> 1) & 0x00FFFFFFu);
            prev_fb_[w].swap(keep); hist_mean_[w][1] = p1; hist_mean_[w][0] = m;
        }
    }
    video_frames++;
}

}  // namespace nds
