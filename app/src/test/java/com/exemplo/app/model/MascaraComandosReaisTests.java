package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Comandos como uma pessoa ou a IA os escreve, sozinhos e entre linhas com aspas que não são do terminal. O § é o segredo, e o ⏎,
 * a quebra de linha.
 */
class MascaraComandosReaisTests {

    private static final String COMPRIDO = "Inv3ntado" + "91abc";
    private static final List<String> SEGREDOS = List.of(COMPRIDO, "zqxk", "zq.b/c+d=", "zq3nh@!x");
    private static final List<String> ANTES = List.of("", "# don't commit this\n", "# the '90s\n", "git commit -m \"Don't leak\" && ",
            "curl -s \"http://a.com?x=1&y=2\"; ", "read -p \"Senha: \" X\n");
    private static final List<String> DEPOIS = List.of("", "\n# it's ok", " && echo \"it's done\"");

    @ParameterizedTest
    @ValueSource(strings = {"PGPASSWORD=§ psql -h localhost -U app loja", "PGPASSWORD='§' psql -c \"SELECT * FROM x WHERE nome = 'ana'\"",
            "mysql -u root --password='§' loja -e \"show tables\"", "docker login -u ana --password § registry.io",
            "docker run -e \"POSTGRES_PASSWORD=§\" -d postgres", "echo 'API_KEY=§' >> .env",
            "cat > .env <<'EOF'⏎DB_USER=ana⏎DB_PASSWORD='§'⏎EOF", "cat <<EOF > c.json⏎{⏎  \"user\": \"ana\",⏎  \"password\": \"§\"⏎}⏎EOF",
            "curl -s -u ana:§ https://a.com | jq '.itens[] | .nome'", "curl https://a.com \\⏎  -u \"ana:§\" \\⏎  -H \"Accept: */*\"",
            "RESP=$(curl -s -H \"Authorization: Bearer §\" http://a.com | jq -r '.id'); echo \"$RESP\"",
            "curl -X POST https://a.com -d '{\"usuario\": \"ana\", \"password\": \"§\"}'",
            "curl -X POST https://a.com -d \"{\\\"password\\\": \\\"§\\\"}\"", "curl \"https://a.com/dados?api_key=§&pagina=2\"",
            "psql \"postgresql://ana:§@localhost:5432/loja\" -c 'select 1'", "sed -i \"s/^DB_PASSWORD=.*/DB_PASSWORD=§/\" .env",
            "ssh ana@host 'DB_PASSWORD=\"§\" ./deploy.sh'", "bash -c 'export TOKEN=\"§\"; mvn test'",
            "./mvnw spring-boot:run -Dspring-boot.run.arguments=\"--spring.datasource.password=§\"",
            "python3 - <<'PY'⏎password = \"§\"⏎requests.get(\"x\", auth=(\"ana\", password))⏎PY",
            "node -e \"const token = '§'; run(token)\"", "[ -z \"$TOKEN\" ] && export TOKEN=§"})
    void segredoDeComandoRealSomeComQualquerVizinho(String comando) {
        for (String segredo : SEGREDOS) {
            for (String antes : ANTES) {
                for (String depois : DEPOIS) {
                    String cru = antes + comando.replace("⏎", "\n").replace("§", segredo) + depois;
                    assertThat(TextoSeguro.de(new TextoCru(cru)).valor()).as(cru).doesNotContain(segredo);
                }
            }
        }
    }
}
