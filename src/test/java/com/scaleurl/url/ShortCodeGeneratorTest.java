package com.scaleurl.url;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShortCodeGeneratorTest {

    @Test
    void generatesSixCharacterBase62Code() {
        String code = new ShortCodeGenerator().generate();

        assertThat(code).hasSize(ShortCodeGenerator.LENGTH);
        assertThat(code).matches("[0-9A-Za-z]{6}");
    }
}
