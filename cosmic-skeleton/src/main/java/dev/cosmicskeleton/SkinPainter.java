package dev.cosmicskeleton;

/**
 * Pinta a skin do esqueleto cósmico em ALTA RESOLUÇÃO (64 * quality pixels de lado).
 * Como o modelo do jogador usa UVs normalizados, uma textura maior que 64x64 mostra
 * o mesmo desenho, só que com muito mais detalhe: nebulosa suave, estrelas redondas
 * e brilho nas bordas, em vez de blocos pixelados.
 *
 * Esta classe NÃO depende do Minecraft e roda numa thread própria.
 */
public final class SkinPainter {
    private static final int NONE = 0, VOID = 1, BONE = 2, SKULL = 3, SOCKET = 4,
            PUPIL_L = 5, PUPIL_R = 6, TOOTH = 7, HOOD = 8, ROBE = 9, TRIM = 10;

    private static final float[] STOPS = {0.00f, 0.25f, 0.45f, 0.62f, 0.78f, 0.92f, 1.00f};
    private static final int[][] COLORS = {
            {8, 4, 24}, {30, 12, 90}, {80, 30, 170}, {190, 50, 200}, {60, 160, 255}, {150, 240, 255}, {255, 255, 255}};

    private final byte[] base = new byte[64 * 64];
    private byte[] kind = new byte[0];
    private float[] rim = new float[0];
    private int scale = -1;
    private int size = 0;
    private boolean bSlim, bHood, bRobe;

    // ---------------------------------------------------------------- máscara

    public boolean needsRebuild(int s, boolean slim, boolean hood, boolean robe) {
        return s != scale || slim != bSlim || hood != bHood || robe != bRobe;
    }

    public void rebuild(int s, boolean slim, boolean hood, boolean robe) {
        buildBase(slim, hood, robe);
        scale = s;
        size = 64 * s;
        bSlim = slim;
        bHood = hood;
        bRobe = robe;

        kind = new byte[size * size];
        rim = new float[size * size];
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
                kind[y * size + x] = base[(y / s) * 64 + (x / s)];

        // Brilho de borda: quão perto cada pixel está de uma mudança de material
        int r = Math.max(1, s / 2);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int i = y * size + x;
                int k = kind[i];
                if (k != BONE && k != SKULL && k != HOOD && k != ROBE) continue;
                int best = r + 1;
                for (int dy = -r; dy <= r; dy++) {
                    int ny = y + dy;
                    if (ny < 0 || ny >= size) continue;
                    for (int dx = -r; dx <= r; dx++) {
                        int nx = x + dx;
                        if (nx < 0 || nx >= size) continue;
                        if (kind[ny * size + nx] != k) {
                            int d = Math.max(Math.abs(dx), Math.abs(dy));
                            if (d < best) best = d;
                        }
                    }
                }
                if (best <= r) rim[i] = (r + 1 - best) / (float) (r + 1);
            }
        }
    }

    private void rect(int kindId, int x, int y, int w, int h) {
        for (int j = y; j < y + h; j++)
            for (int i = x; i < x + w; i++)
                if (i >= 0 && i < 64 && j >= 0 && j < 64) base[j * 64 + i] = (byte) kindId;
    }

    private void buildBase(boolean slim, boolean hood, boolean robe) {
        java.util.Arrays.fill(base, (byte) NONE);
        int aw = slim ? 3 : 4;

        // Crânio
        rect(SKULL, 8, 0, 16, 8);
        rect(SKULL, 0, 8, 32, 8);
        rect(SOCKET, 9, 11, 2, 2);
        rect(SOCKET, 13, 11, 2, 2);
        rect(PUPIL_L, 10, 12, 1, 1);
        rect(PUPIL_R, 13, 12, 1, 1);
        rect(SOCKET, 11, 13, 2, 1);
        for (int i = 0; i < 6; i++) rect(i % 2 == 1 ? TOOTH : SOCKET, 9 + i, 14, 1, 1);

        // Tronco: coluna, costelas e pelve
        rect(VOID, 16, 20, 24, 12);
        rect(VOID, 20, 16, 16, 4);
        rect(BONE, 21, 16, 6, 4);
        rect(BONE, 29, 16, 6, 4);
        for (int ox : new int[]{20, 32}) {
            rect(BONE, ox + 3, 20, 2, 12);
            for (int ry : new int[]{21, 24, 27}) rect(BONE, ox + 1, ry, 6, 2);
            rect(BONE, ox + 1, 30, 6, 2);
        }
        for (int sx : new int[]{16, 28})
            for (int ry : new int[]{21, 24, 27}) rect(BONE, sx + 1, ry, 2, 2);

        // Membros
        limb(0, 16, 4);
        limb(16, 48, 4);
        limb(40, 16, aw);
        limb(32, 48, aw);

        // Capuz
        if (hood) {
            rect(HOOD, 40, 0, 8, 8);
            rect(HOOD, 32, 8, 8, 8);
            rect(HOOD, 48, 8, 16, 8);
            rect(HOOD, 40, 8, 8, 2);
            rect(HOOD, 40, 10, 1, 6);
            rect(HOOD, 47, 10, 1, 6);
            rect(TRIM, 41, 10, 6, 1);
        }

        // Manto + ombreiras
        if (robe) {
            rect(ROBE, 20, 32, 8, 4);
            rect(ROBE, 16, 36, 4, 12);
            rect(ROBE, 20, 36, 8, 12);
            rect(ROBE, 28, 36, 4, 12);
            rect(ROBE, 32, 36, 8, 12);
            rect(TRIM, 16, 47, 4, 1);
            rect(TRIM, 20, 47, 8, 1);
            rect(TRIM, 28, 47, 4, 1);
            rect(TRIM, 32, 47, 8, 1);
            rect(TRIM, 23, 36, 2, 12);
            pauldron(40, 32, aw);
            pauldron(48, 48, aw);
        }
    }

    private void limb(int ox, int oy, int fw) {
        rect(VOID, ox, oy + 4, 8 + 2 * fw, 12);
        rect(VOID, ox + 4, oy, 2 * fw, 4);
        int[] starts = {ox, ox + 4, ox + 4 + fw, ox + 8 + fw};
        int[] widths = {4, fw, 4, fw};
        for (int i = 0; i < 4; i++) {
            int s = starts[i], w = widths[i];
            rect(BONE, s + 1, oy + 4, w >= 4 ? 2 : 1, 12);
            rect(BONE, s, oy + 8, w, 2);
        }
        int tw = Math.max(1, fw - 2);
        rect(BONE, ox + 5, oy + 1, tw, 2);
        rect(BONE, ox + 5 + fw, oy + 1, tw, 2);
    }

    private void pauldron(int ox, int oy, int fw) {
        rect(ROBE, ox + 4, oy, 2 * fw, 4);
        int[] starts = {ox, ox + 4, ox + 4 + fw, ox + 8 + fw};
        int[] widths = {4, fw, 4, fw};
        for (int i = 0; i < 4; i++) {
            rect(ROBE, starts[i], oy + 4, widths[i], 4);
            rect(TRIM, starts[i], oy + 7, widths[i], 1);
        }
    }

    // ------------------------------------------------------------------ pintura

    /** Escreve size*size pixels em ABGR (formato do NativeImage). */
    public void paint(int[] out, float t, CosmicConfig c, float yaw, float pitch) {
        float ox = c.parallax ? yaw * 0.003f : 0f;
        float oy = c.parallax ? pitch * 0.003f : 0f;
        float inv = 1f / size;
        for (int y = 0; y < size; y++) {
            float v = (y + 0.5f) * inv;
            for (int x = 0; x < size; x++) {
                int i = y * size + x;
                int k = kind[i];
                if (k == NONE) {
                    out[i] = 0;
                    continue;
                }
                float u = (x + 0.5f) * inv;
                int argb = color(k, i, x, y, u, v, t, ox, oy, c);
                out[i] = (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
            }
        }
    }

    private int color(int k, int i, int x, int y, float u, float v, float t, float ox, float oy, CosmicConfig c) {
        boolean rb = c.rainbow;
        switch (k) {
            case VOID:
                return mix(0xFF050212, cosmic(u, v, t, ox, oy, rb), 0.10f);
            case BONE:
                return glow(cosmic(u, v, t, ox, oy, rb), rim[i], 0.55f, t, rb);
            case SKULL: {
                int cos = cosmic(u, v, t, ox, oy, rb);
                if (c.cosmicSkull) return glow(cos, rim[i], 0.55f, t, rb);
                float sh = 0.88f + 0.12f * fbm(u * 45f, v * 45f, 5);
                int bone = rgb((int) (232 * sh), (int) (226 * sh), (int) (240 * sh));
                float tint = 0.10f + 0.05f * (float) Math.sin(t * 1.5f + u * 20f);
                return glow(mix(bone, cos, tint), rim[i], 0.40f, t, rb);
            }
            case SOCKET:
                return 0xFF030108;
            case PUPIL_L:
            case PUPIL_R: {
                float lx = ((x % scale) + 0.5f) / scale - 0.5f;
                float ly = ((y % scale) + 0.5f) / scale - 0.5f;
                float g = clamp(1f - (lx * lx + ly * ly) * 1.8f);
                g = g * g;
                float p = 0.70f + 0.30f * (float) Math.sin(t * 4f + (k == PUPIL_R ? 1.5f : 0f));
                int eye;
                if (rb) eye = hsv(t * 0.2f + (k == PUPIL_R ? 0.5f : 0f), 0.9f, 1f);
                else eye = (k == PUPIL_L) ? rgb(255, 60, 220) : rgb(80, 240, 255);
                return mix(0xFF030108, eye, g * p);
            }
            case TOOTH: {
                float fy = ((y % scale) + 0.5f) / scale;
                float sh = 0.9f + 0.1f * fy;
                return rgb((int) (238 * sh), (int) (232 * sh), (int) (246 * sh));
            }
            case HOOD:
                return withAlpha(glow(scaleRgb(cosmic(u, v, t, ox, oy, rb), 0.72f), rim[i], 0.40f, t, rb), 205);
            case ROBE:
                return withAlpha(glow(scaleRgb(cosmic(u, v, t, ox, oy, rb), 0.55f), rim[i], 0.40f, t, rb), 185);
            case TRIM:
                return mix(hsv(t * 0.08f + (u + v) * 2f, 0.65f, 1f), 0xFFFFFFFF, 0.25f);
            default:
                return 0;
        }
    }

    // ------------------------------------------------------------- efeito cósmico

    /** Nebulosa suave em duas camadas (com paralaxe) + três camadas de estrelas redondas. */
    static int cosmic(float u, float v, float t, float ox, float oy, boolean rainbow) {
        float n1 = fbm(u * 3.2f + t * 0.012f + ox * 0.25f, v * 3.2f - t * 0.008f + oy * 0.25f, 1);
        float n2 = fbm(u * 7.0f - t * 0.025f + ox * 0.60f, v * 7.0f + t * 0.018f + oy * 0.60f, 4);
        float n = clamp((0.55f * n1 + 0.45f * n2 - 0.22f) * 1.7f);

        int base = rainbow ? hsv(n * 0.75f + t * 0.03f + u * 0.6f, 0.78f, 0.12f + 0.88f * n) : palette(n);

        float s1 = star(u, v, t, ox, oy, 24f, 0.4f, 11, 0.50f);
        float s2 = star(u, v, t, ox, oy, 15f, 0.7f, 23, 0.60f);
        float s3 = star(u, v, t, ox, oy, 9f, 1.0f, 37, 0.75f);

        int r = (base >> 16) & 0xFF, g = (base >> 8) & 0xFF, b = base & 0xFF;
        r += (int) (s1 * 260f + s2 * 331f + s3 * 408f);
        g += (int) (s1 * 305f + s2 * 331f + s3 * 344f);
        b += (int) (s1 * 331f + s2 * 331f + s3 * 392f);
        return rgb(r, g, b);
    }

    /** Uma camada de estrelas: cada célula pode ter uma estrela com brilho suave e cintilante. */
    private static float star(float u, float v, float t, float ox, float oy,
                              float cells, float depth, int seed, float threshold) {
        float x = u * cells + ox * depth * 20f;
        float y = v * cells + oy * depth * 20f;
        int cx = (int) Math.floor(x), cy = (int) Math.floor(y);
        float h = hash(cx, cy, seed);
        if (h < threshold) return 0f;
        float sx = cx + 0.25f + 0.5f * hash(cx, cy, seed + 1);
        float sy = cy + 0.25f + 0.5f * hash(cx, cy, seed + 2);
        float dx = x - sx, dy = y - sy;
        float d2 = dx * dx + dy * dy;
        float r = 0.09f + 0.14f * hash(cx, cy, seed + 3);
        float r2 = r * r;
        if (d2 > r2 * 12f) return 0f;
        float f = 1f / (1f + 6f * d2 / r2);
        f = f * f;
        float tw = 0.6f + 0.4f * (float) Math.sin(t * (1.2f + 2.5f * hash(cx, cy, seed + 4)) + h * 50f);
        return f * tw * (0.5f + 0.5f * hash(cx, cy, seed + 5));
    }

    /** Brilho claro nas bordas dos ossos, como o halo do Infinito. */
    static int glow(int col, float rim, float strength, float t, boolean rainbow) {
        if (rim <= 0f) return col;
        int rimCol = rainbow ? hsv(t * 0.1f, 0.4f, 1f) : 0xFFB4EBFF;
        return mix(col, rimCol, rim * rim * strength);
    }

    // ----------------------------------------------------------------- utilitários

    private static float fbm(float x, float y, int seed) {
        return 0.55f * vnoise(x, y, seed)
                + 0.30f * vnoise(x * 2.1f + 5.2f, y * 2.1f + 1.3f, seed + 1)
                + 0.15f * vnoise(x * 4.3f + 9.1f, y * 4.3f + 3.7f, seed + 2);
    }

    private static int palette(float n) {
        for (int i = 0; i < STOPS.length - 1; i++) {
            if (n <= STOPS[i + 1]) {
                float f = (n - STOPS[i]) / (STOPS[i + 1] - STOPS[i]);
                int[] a = COLORS[i], b = COLORS[i + 1];
                return rgb((int) (a[0] + (b[0] - a[0]) * f),
                        (int) (a[1] + (b[1] - a[1]) * f),
                        (int) (a[2] + (b[2] - a[2]) * f));
            }
        }
        return rgb(255, 255, 255);
    }

    private static float vnoise(float x, float y, int seed) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = hash(x0, y0, seed), b = hash(x0 + 1, y0, seed);
        float c = hash(x0, y0 + 1, seed), d = hash(x0 + 1, y0 + 1, seed);
        return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
    }

    private static float hash(int x, int y, int s) {
        int h = x * 374761393 + y * 668265263 + s * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / 16777216f;
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static int rgb(int r, int g, int b) {
        return 0xFF000000 | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int mix(int a, int b, float f) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - f) + ((b >> 16) & 0xFF) * f);
        int g = (int) (((a >> 8) & 0xFF) * (1 - f) + ((b >> 8) & 0xFF) * f);
        int bl = (int) ((a & 0xFF) * (1 - f) + (b & 0xFF) * f);
        return rgb(r, g, bl);
    }

    static int scaleRgb(int c, float f) {
        return rgb((int) (((c >> 16) & 0xFF) * f), (int) (((c >> 8) & 0xFF) * f), (int) ((c & 0xFF) * f));
    }

    private static int withAlpha(int c, int alpha) {
        return (alpha << 24) | (c & 0x00FFFFFF);
    }

    private static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        float hh = h * 6f;
        int i = (int) hh;
        float f = hh - i;
        float p = v * (1 - s), q = v * (1 - s * f), u = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i % 6) {
            case 0: r = v; g = u; b = p; break;
            case 1: r = q; g = v; b = p; break;
            case 2: r = p; g = v; b = u; break;
            case 3: r = p; g = q; b = v; break;
            case 4: r = u; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        return rgb((int) (r * 255), (int) (g * 255), (int) (b * 255));
    }
}
