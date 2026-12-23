package com.silviosanto.reviewManager.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ReleaseDatesTest {

    @ParameterizedTest
    @CsvSource({"28/03/1973,1973-03-28", "3/1973,1973-03", "1973,1973", "1973-03-28,1973-03-28", "1973-03,1973-03"})
    void acceptsFullAndPartialDates(String text, String stored) {
        assertThat(ReleaseDates.parse(text)).isEqualTo(stored);
        assertThat(ReleaseDates.parse(ReleaseDates.toItalian(stored))).isEqualTo(stored);
    }

    @ParameterizedTest
    @ValueSource(strings = {"31/02/1973", "13/1973", "73", "marzo 1973", "1200", "3000", "1973-13"})
    void rejectsImpossibleDates(String text) {
        assertThatIllegalArgumentException().isThrownBy(() -> ReleaseDates.parse(text));
    }

    @Test
    void coverColorPrefersVividColorsOverBackground() throws IOException {
        BufferedImage cover = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 400; x++) for (int y = 0; y < 400; y++) cover.setRGB(x, y, (y < 120 ? Color.RED : Color.BLACK).getRGB());
        assertThat(CoverImages.color(png(cover))).contains("#ff0000");
    }

    @Test
    void blackAndWhiteCoverGivesAGrayAndBrokenFilesGiveNothing() throws IOException {
        BufferedImage cover = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 200; x++) for (int y = 0; y < 200; y++) cover.setRGB(x, y, 0x808080);
        assertThat(CoverImages.color(png(cover))).contains("#808080");
        assertThat(CoverImages.color("non è un'immagine".getBytes())).isEmpty();
    }

    @Test
    void thumbnailIsSmallAndSquare() throws IOException {
        byte[] thumbnail = CoverImages.thumbnail(png(new BufferedImage(1500, 1000, BufferedImage.TYPE_INT_ARGB))).orElseThrow();
        BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(thumbnail));
        assertThat(image.getWidth()).isEqualTo(200);
        assertThat(image.getHeight()).isEqualTo(200);
        assertThat(CoverImages.thumbnail(new byte[]{1, 2, 3})).isEmpty();
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
