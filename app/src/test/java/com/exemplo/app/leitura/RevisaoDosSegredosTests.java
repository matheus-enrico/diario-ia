package com.exemplo.app.leitura;

import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.TesteDoDiario;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Erros achados na revisão da #7, pela rota dos detalhes. No exemplo, V é o segredo e o ⏎, a quebra de linha. */
class RevisaoDosSegredosTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String HORA = "2026-12-23T14:30:00.000Z";

    /** Entre o nome e o "=" vem o tipo: o segredo é o que está depois do "=". */
    @ParameterizedTest
    @ValueSource(strings = {
            "cat > a.ts <<'F'⏎const token: string = 'V';⏎F",
            "cat > a.ts <<'F'⏎private readonly apiKey: string = \"V\";⏎F",
            "cat > a.py <<'F'⏎def entra(password: str = \"V\"):⏎    pass⏎F",
            "cat > A.kt <<'F'⏎val senha: String = \"V\"⏎F",
            "cat > a.rs <<'F'⏎let token: &str = \"V\";⏎F",
            "echo 'const token: string = \"V\"' > a.ts"})
    void segredoDepoisDoTipoDaVariavelNaoVaza(String comando) throws Exception {
        for (String segredo : new String[] {"Inventado" + "91abc", "zeca"}) {
            assertThat(detalhes(comando.replace("V", segredo))).as(segredo).doesNotContain(segredo);
        }
    }

    /** Nenhum destes tem segredo: o "-u" é de outro comando, ou nem é "-u". */
    @ParameterizedTest
    @ValueSource(strings = {
            "curl -s http://localhost:8080/ && date -u +%H:%M:%S",
            "curl -s http://localhost:8080/ > a.json; date -u +\"%Y-%m-%dT%H:%M:%SZ\"",
            "curl -sf http://localhost:8080/ && mvn test -DbaseUrl=http://localhost:8080",
            "curl -s http://localhost:8080/ && docker-compose run -u 1000:1000 app",
            "curl -s http://localhost:8080/ && DOCKER_BUILDKIT=1 docker run -u 1000:1000 app",
            "curl -s http://localhost:8080/ && timeout 60 docker run -u 1000:1000 app"})
    void opcaoDeOutroComandoDepoisDoCurlNaoMuda(String comando) throws Exception {
        detalhes(comando);

        assertThat(banco.sql("SELECT detalhe FROM acao").query(String.class).single()).isEqualTo(comando);
    }

    private String detalhes(String comando) throws Exception {
        comecaVazio();
        escreve("s1.jsonl", uso("s1", LOJA, HORA, "toolu_1", "Bash", "command", comando.replace("⏎", "\n")));
        rodada.executa();
        return pagina(dia("2026-12-23").blocos().getFirst().linhas().getFirst().endereco());
    }
}
