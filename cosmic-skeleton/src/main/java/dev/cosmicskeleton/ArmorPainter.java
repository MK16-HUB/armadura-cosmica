package dev.cosmicskeleton;

/**
 * Pinta as duas texturas da armadura de netherita (peitoral/capacete/botas e calças)
 * com o mesmo efeito cósmico da skin. A forma vem da textura original da armadura.
 */
final class ArmorPainter {
    private final ArmorMask[] masks = new ArmorMask[2];
    private final boolean[][] solid = new boolean[2][];
    private final float[][] shade = new float[2][];
    private final float[][] rim = new float[2][];
    private int scale = -1, w, h;

    void setMasks(ArmorMask a, ArmorMask b) {
        masks[0] = a;
        masks[1] = b;
        scale = -1;
    }

    boolean needsRebuild(int s) {
        return s != scale;
    }

    int width() {
        return w;
    }

    int height() {
        return h;
    }

    private static int clampIdx(int v, int n) {
        return v < 0 ? 0 : (v >= n ? n - 1 : v);
    }

    private static float clampF(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    void rebuild(int s) {
        scale = s;
        w = 64 * s;
        h = 32 * s;
        int r = Math.max(2, s);

        for (int m = 0; m < 2; m++) {
            ArmorMask mk = masks[m];
            boolean[] sol = new boolean[w * h];
            float[] sh = new float[w * h];
            float[] rm = new float[w * h];

            for (int y = 0; y < h; y++) {
                int ny = Math.min(mk.h - 1, (int) ((y + 0.5f) * mk.h / h));
                float fy = (y + 0.5f) * mk.h / h - 0.5f;
                int y0 = (int) Math.floor(fy);
                float ty = fy - y0;
                int y1 = clampIdx(y0 + 1, mk.h);
                y0 = clampIdx(y0, mk.h);
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    int nx = Math.min(mk.w - 1, (int) ((x + 0.5f) * mk.w / w));
                    sol[i] = mk.alpha[ny * mk.w + nx] > 0.5f;

                    float fx = (x + 0.5f) * mk.w / w - 0.5f;
                    int x0 = (int) Math.floor(fx);
                    float tx = fx - x0;
                    int x1 = clampIdx(x0 + 1, mk.w);
                    x0 = clampIdx(x0, mk.w);
                    float top = mk.lum[y0 * mk.w + x0] * (1 - tx) + mk.lum[y0 * mk.w + x1] * tx;
                    float bot = mk.lum[y1 * mk.w + x0] * (1 - tx) + mk.lum[y1 * mk.w + x1] * tx;
                    float l = top * (1 - ty) + bot * ty;
                    sh[i] = clampF(0.55f + 0.45f * l / mk.mean, 0.5f, 1.35f);
                }
            }

            // brilho nas bordas da silhueta
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (!sol[i]) continue;
                    int best = r + 1;
                    for (int dy = -r; dy <= r; dy++) {
                        int yy = y + dy;
                        if (yy < 0 || yy >= h) continue;
                        for (int dx = -r; dx <= r; dx++) {
                            int xx = x + dx;
                            if (xx < 0 || xx >= w) continue;
                            if (!sol[yy * w + xx]) {
                                int d = Math.max(Math.abs(dx), Math.abs(dy));
                                if (d < best) best = d;
                            }
                        }
                    }
                    if (best <= r) rm[i] = (r + 1 - best) / (float) (r + 1);
                }
            }
            solid[m] = sol;
            shade[m] = sh;
            rim[m] = rm;
        }
    }

    /** o1 = textura principal (humanoid), o2 = calças (humanoid_leggings). Saída em ABGR. */
    void paint(int[] o1, int[] o2, float t, CosmicConfig c, float yaw, float pitch) {
        float ox = c.parallax ? yaw * 0.003f : 0f;
        float oy = c.parallax ? pitch * 0.003f : 0f;
        boolean rb = c.rainbow;
        float invU = 1f / w;
        float invV = 0.5f / h; // a textura é 2:1; mantém a nebulosa com proporção natural

        for (int y = 0; y < h; y++) {
            float v = (y + 0.5f) * invV;
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                boolean a = solid[0][i], b = solid[1][i];
                if (!a && !b) {
                    o1[i] = 0;
                    o2[i] = 0;
                    continue;
                }
                float u = (x + 0.5f) * invU;
                int cos = SkinPainter.cosmic(u, v, t, ox, oy, rb);
                o1[i] = a ? abgr(color(cos, 0, i, t, rb)) : 0;
                o2[i] = b ? abgr(color(cos, 1, i, t, rb)) : 0;
            }
        }
    }

    private int color(int cos, int m, int i, float t, boolean rb) {
        int col = SkinPainter.scaleRgb(cos, shade[m][i]);
        return SkinPainter.glow(col, rim[m][i], 0.60f, t, rb);
    }

    private static int abgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb >> 16) & 0xFF) | ((argb & 0xFF) << 16);
    }
}
