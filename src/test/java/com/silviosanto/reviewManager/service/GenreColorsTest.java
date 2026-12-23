package com.silviosanto.reviewManager.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GenreColorsTest {

    @Test
    void everyNewGenreGetsAnUnusedColor() {
        List<String> used = new ArrayList<>(List.of("#6366F1"));
        for (int i = 0; i < 100; i++) used.add(GenreColors.next(used));

        assertThat(used.get(1)).isEqualTo("#f97316");
        assertThat(used.subList(1, used.size())).doesNotHaveDuplicates().allMatch(color -> color.matches("#[0-9a-f]{6}"));
    }
}
