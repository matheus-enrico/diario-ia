package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Código e configuração em que o segredo não vem logo depois do nome e do sinal. No exemplo, V é o segredo e o ⏎, a quebra de linha. */
class MascaraDeclaracoesTests {

    private static final String O = "[OCULTO]";

    /** O que vem depois do sinal é o tipo, ou o tipo vem antes do sinal. */
    @ParameterizedTest
    @ValueSource(strings = {
            "const token: string = 'V'", "let token: string | null = \"V\";", "let token: string | null=\"V\"", "token: Optional[str] = \"V\"",
            "token: str | None = V", "password: str = \"V\"", "password: str=\"V\"", "let token: &str = \"V\";", "val senha: String = \"V\"",
            "var token: String? = \"V\"", "token : string = \"V\"", "cfg[\"token\"]: str = \"V\"", "`token`: string = \"V\"",
            "token?: string = \"V\"", "const token: string =⏎  \"V\"", "token: \"Token\" = \"V\"",
            "var password string = \"V\"", "var token *string = V", "var token []byte = []byte(\"V\")", "const token string = `V`",
            "public string Password { get; set; } = \"V\";", "public string Password { get; init; } = V;"})
    void tipoJuntoDoNomeEscondeOTextoInteiro(String forma) {
        confere(forma, O);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "const token = process.env.TOKEN || 'V';", "const token = process.env.TOKEN ?? \"V\";", "token = args.token or \"V\"",
            "val token = env ?: \"V\"", "token = prod ? \"V\" : \"x\"", "token = prod ? outro : \"V\"", "token = \"a\" if x else \"V\"",
            "token = \"a\" + \"V\"", "{token: env.TOKEN || \"V\"}", "user, token := \"ana\", \"V\"", "password, user = \"V\", \"ana\"",
            "let (user, token) = (\"ana\", \"V\");"})
    void maisDeUmValorEscondeOTextoInteiro(String forma) {
        confere(forma, O);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "- name: DB_PASSWORD⏎  value: V", "- name: DB_PASSWORD⏎  value: \"V\"", "{\"name\": \"DB_PASSWORD\", \"value\": \"V\"}",
            "{ name = \"TOKEN\", value = \"V\" }", "variable \"token\" {⏎  type = string⏎  default = \"V\"⏎}"})
    void nomeNumCampoEValorNoOutroEscondeOTextoInteiro(String forma) {
        confere(forma, O);
    }

    @ParameterizedTest
    @ValueSource(strings = {"token:⏎V", "token:⏎⏎V", "senha:⏎V⏎nome: ana", "password:⏎\"V\"", "echo \"token:⏎V\"", "**Senha:**⏎V",
            "echo 'token = \"\"\"⏎V⏎\"\"\"' > a.toml", "token = \"\"\"⏎V⏎\"\"\""})
    void valorNaLinhaDeBaixoEscondeOTextoInteiro(String forma) {
        confere(forma, O);
    }

    /** Aqui não há dúvida: um sinal, e o valor logo depois. */
    @ParameterizedTest
    @ValueSource(strings = {
            "const token =⏎  \"V\";", "var token = \"V\"", "token := \"V\"", "token ||= \"V\"", "token ??= \"V\"", "token += \"V\"",
            "token => \"V\"", ":token => \"V\"", "String password = \"V\";", "char token[] = \"V\";", "const token = \"V\" as string",
            "token = \"V\" # x = 1", "db.password=V⏎a = b", "token: V e segue a frase", "o token: V⏎a = b",
            "{\"password\":\"V\",\"sql\":\"a = 1\"}", "UPDATE t SET token = 'V', x = 1", "login(password=\"V\", user=\"ana\")",
            "curl -H X-Api-Key:V https://x.exemplo/?a=1", "curl -H \"X-Api-Key: V\" -d \"a = b\" x", "token: V && X=1 mvn test",
            "token: V a == b", "token: V X=\"1\" mvn test", "TOKEN=V X=1 mvn test", "TOKEN=V || ls", "const token = 'V'; const a = b || 'c';"})
    void valorLogoDepoisDoSinalSaiSozinho(String forma) {
        confere(forma, forma.replace("V", O));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Senha:", "Senha:⏎", "read -p \"Senha:⏎\" X", "echo \"Senha:⏎  \" && ls", "echo \"token=⏎\" && ls", "TOKEN=⏎mvn test",
            "if (token) x = 1", "const { token, user } = req.body;", "f(token, nome = \"a\")", "def f(token, x=\"1\", y=\"2\"):",
            "token, err := jwt.Parse(x)", "token, err = \"\", \"\"", "var token string⏎x = 1", "var token string = \"\"",
            "public string Token { get; set; }", "public string Token { get; set; } = \"\";", "- name: DB_PASSWORD⏎  value: \"\"",
            "interface Token { type: string; value: string; }", "variable \"token\" {⏎  type = string⏎  sensitive = true⏎}",
            "enum TokenType { Ident = \"IDENT\" }", "SELECT token FROM x WHERE id = 3", "export TOKEN && X=1 mvn test",
            "test $token -eq 1 && a = b"})
    void nomeSemValorNaoEscondeNada(String forma) {
        confere(forma, forma);
    }

    private static void confere(String forma, String esperado) {
        for (String segredo : new String[] {"Inventado" + "91abc", "zeca"}) {
            String texto = forma.replace("⏎", "\n").replace("V", segredo);
            assertThat(TextoSeguro.de(new TextoCru(texto)).valor()).as(texto)
                    .isEqualTo(esperado.replace("⏎", "\n").replace("V", segredo));
        }
    }
}
