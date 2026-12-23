package com.silviosanto.reviewManager.service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;

/** Miniature e colori ricavati dalle copertine. Vuoti se il formato non è leggibile (per esempio WebP). */
public final class CoverImages {

    private static final int HUES = 24;
    private static final int SAMPLES = 100;
    private static final int THUMBNAIL_SIZE = 200;
    /** Sotto questa vivacità media la copertina è di fatto in bianco e nero. */
    private static final double MIN_COLORFULNESS = 0.06;

    private CoverImages() {
    }

    /** Quadrata e in JPEG, ritagliata al centro. */
    public static Optional<byte[]> thumbnail(byte[] image) {
        try {
            BufferedImage source = readSmall(image, THUMBNAIL_SIZE * 2);
            if (source == null) return Optional.empty();
            int side = Math.min(source.getWidth(), source.getHeight());
            int x = (source.getWidth() - side) / 2, y = (source.getHeight() - side) / 2;

            BufferedImage result = new BufferedImage(THUMBNAIL_SIZE, THUMBNAIL_SIZE, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = result.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, 0, 0, THUMBNAIL_SIZE, THUMBNAIL_SIZE, x, y, x + side, y + side, Color.WHITE, null);
            graphics.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            return ImageIO.write(result, "jpg", out) ? Optional.of(out.toByteArray()) : Optional.empty();
        } catch (IOException | RuntimeException e) {
            return Optional.empty(); // immagini rovinate: i lettori possono lanciare di tutto
        }
    }

    /** Il colore più presente tra quelli vivaci, altrimenti il grigio medio. */
    public static Optional<String> color(byte[] image) {
        try {
            BufferedImage pixels = readSmall(image, SAMPLES);
            return pixels == null ? Optional.empty() : Optional.of(dominant(pixels));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Legge un pixel ogni tanto: anche una copertina enorme occupa poca memoria. */
    private static BufferedImage readSmall(byte[] image, int minimumSide) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(image))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int step = Math.max(1, Math.min(reader.getWidth(0), reader.getHeight(0)) / minimumSide);
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    private static String dominant(BufferedImage image) {
        double[] weight = new double[HUES];
        double[][] sums = new double[HUES][3];
        double[] total = new double[3];
        double colorfulness = 0;
        int count = image.getWidth() * image.getHeight();

        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int[] channels = {rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255};
                float[] hsb = Color.RGBtoHSB(channels[0], channels[1], channels[2], null);
                double vivid = hsb[1] * hsb[2];
                int hue = Math.min(HUES - 1, (int) (hsb[0] * HUES));
                weight[hue] += vivid;
                colorfulness += vivid;
                for (int c = 0; c < 3; c++) {
                    sums[hue][c] += channels[c] * vivid;
                    total[c] += channels[c];
                }
            }
        }

        if (colorfulness / count < MIN_COLORFULNESS) return hex(total, count);
        int best = 0;
        for (int hue = 1; hue < HUES; hue++) if (weight[hue] > weight[best]) best = hue;
        return hex(sums[best], weight[best]);
    }

    private static String hex(double[] sums, double divisor) {
        return "#%02x%02x%02x".formatted(
                Math.round(sums[0] / divisor), Math.round(sums[1] / divisor), Math.round(sums[2] / divisor));
    }
}
