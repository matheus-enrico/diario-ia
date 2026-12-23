package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Da revisão da #7: formas da seção 4.3 em que o segredo começa com pontuação e fica à vista. O § é o segredo. */
class RevisaoAspaSoltaTests {

    private static final String SEGREDO = "Inventado" + "91abc";

    @ParameterizedTest
    @ValueSource(strings = {"# don't commit\nexport DB_PASSWORD='&§'", "# Don't use in prod\nmysql --password='.§' loja",
            "cat > .env <<EOF\n# don't commit\nDB_PASSWORD='>§'\nEOF", "echo it's ok; TOKEN='.§'", "# copo d'agua\nSENHA=';§'",
            "# 5\" de tela\nPASSWORD=\".§\""})
    void aspaSoltaAntesNaoDeixaOSegredoAVista(String texto) {
        assertThat(guardado(texto)).doesNotContain(SEGREDO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mysql --password ,§ loja", "x --api-key ,§"})
    void opcaoComValorQueComecaComVirgulaEEscondida(String texto) {
        assertThat(guardado(texto)).doesNotContain(SEGREDO);
    }

    private static String guardado(String texto) {
        return TextoSeguro.de(new TextoCru(texto.replace("§", SEGREDO))).valor();
    }
}
