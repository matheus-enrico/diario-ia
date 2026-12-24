package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Sem segredo no texto, nada muda, mesmo com um apóstrofo solto num comentário antes do curl. */
class ApostrofoSemSegredoTests {

    @ParameterizedTest
    @ValueSource(strings = {
            "# Let's check\ncurl -s http://a.com | sort -u\ncurl -s http://b.com",
            "curl -s http://a.com # it's up\ngit push -u origin main\necho \"a: b\"",
            "# copo d'água\ncurl -s http://a.com\ngit push -u origin main\necho \"a: b\""})
    void comentarioComApostrofoNaoEscondeTextoComum(String comando) {
        assertThat(TextoSeguro.de(new TextoCru(comando)).valor()).isEqualTo(comando);
    }
}
