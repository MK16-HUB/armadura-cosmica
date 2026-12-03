package dev.cosmicskeleton;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** Forma (alpha) e luminosidade da textura original da armadura, usadas como máscara do efeito cósmico. */
final class ArmorMask {
    final int w, h;
    final float[] alpha;
    final float[] lum;
    final float mean;

    private ArmorMask(int w, int h, float[] alpha, float[] lum, float mean) {
        this.w = w;
        this.h = h;
        this.alpha = alpha;
        this.lum = lum;
        this.mean = mean;
    }

    static ArmorMask fromStream(InputStream in) throws IOException {
        BufferedImage img = ImageIO.read(in);
        if (img == null) throw new IOException("Imagem de armadura inválida");
        int w = img.getWidth(), h = img.getHeight();
        float[] a = new float[w * h];
        float[] l = new float[w * h];
        double sum = 0;
        int n = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = img.getRGB(x, y);
                float al = ((p >>> 24) & 0xFF) / 255f;
                float r = ((p >> 16) & 0xFF) / 255f;
                float g = ((p >> 8) & 0xFF) / 255f;
                float b = (p & 0xFF) / 255f;
                float lu = 0.299f * r + 0.587f * g + 0.114f * b;
                a[y * w + x] = al;
                l[y * w + x] = lu;
                if (al > 0.5f) {
                    sum += lu;
                    n++;
                }
            }
        }
        float mean = n > 0 ? (float) (sum / n) : 0.5f;
        if (mean < 0.05f) mean = 0.05f;
        // pixels transparentes ficam neutros para não escurecer as bordas
        for (int i = 0; i < a.length; i++) if (a[i] <= 0.5f) l[i] = mean;
        return new ArmorMask(w, h, a, l, mean);
    }

    /** Plano B caso a textura original não possa ser lida: tudo opaco. */
    static ArmorMask solid() {
        int w = 64, h = 32;
        float[] a = new float[w * h];
        float[] l = new float[w * h];
        java.util.Arrays.fill(a, 1f);
        java.util.Arrays.fill(l, 0.5f);
        return new ArmorMask(w, h, a, l, 0.5f);
    }
}
