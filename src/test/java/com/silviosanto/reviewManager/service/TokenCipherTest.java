package com.silviosanto.reviewManager.service;

import com.silviosanto.reviewManager.config.SpotifyProperties;
import org.junit.jupiter.api.Test;

import java.security.GeneralSecurityException;
import java.util.Base64;

import static org.assertj.core.api.Assertions.*;

class TokenCipherTest {

    private static TokenCipher cipher(String key) {
        return new TokenCipher(new SpotifyProperties("id", "secret", "uri", key, "a", "b"));
    }

    private static String key(int fill) {
        byte[] bytes = new byte[32];
        java.util.Arrays.fill(bytes, (byte) fill);
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void roundTripNeverRepeatsTheSameOutput() throws Exception {
        TokenCipher cipher = cipher(key(1));
        String encrypted = cipher.encrypt("token");
        assertThat(encrypted).isNotEqualTo(cipher.encrypt("token"));
        assertThat(cipher.decrypt(encrypted)).isEqualTo("token");
    }

    @Test
    void anotherKeyCannotDecrypt() {
        String encrypted = cipher(key(1)).encrypt("token");
        assertThatThrownBy(() -> cipher(key(2)).decrypt(encrypted)).isInstanceOf(GeneralSecurityException.class);
    }

    @Test
    void placeholderKeysAreNotAccepted() {
        assertThat(cipher("genera-una-chiave").isReady()).isFalse();
        assertThat(cipher("").isReady()).isFalse();
        assertThat(cipher(null).isReady()).isFalse();
    }
}
