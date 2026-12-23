package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Cada forma da seção 4.3 do SPEC. Os segredos são inventados, e os de prefixo conhecido, montados em pedaços. */
class MascaraTests {

    private static final String O = "[OCULTO]";
    private static final String SEGREDO = "Inventado" + "77xyz";

    /** No exemplo, V é o segredo. */
    @ParameterizedTest
    @ValueSource(strings = {
            "senha=V", "password=V", "passwd=V", "pwd=V", "secret=V", "token=V", "api_key=V", "apikey=V", "access_key=V",
            "private_key=V", "client_secret=V", "credential=V", "credentials: V", "X-Api-Key: V", "apiKey: V",
            "DB_PASSWORD=V", "export Minha_Senha_Nova=V", "spring.datasource.password=V", "token.github=V",
            "password:V", "password: V", "password = V", "password=\"V\"", "password='V'", "password: `V`",
            "{\"password\": \"V\"}", "{\"password\":\"V\",\"nome\":\"ana\"}", "{'senha': 'V'}", "{\"token\":\n  \"V\"}",
            "curl -d \"{\\\"password\\\":\\\"V\\\"}\" x", "config[\"password\"] = \"V\"", "{password:V, nome:ana}",
            "--password V", "--password=V", "--token=V", "--token \"V\"", "--db-password 'V' --user ana", "--password \\\n  V",
            "curl -u ana:V https://x.exemplo", "curl -u 'ana:V' x", "/usr/bin/curl -sSu ana:V x", "curl -uana:V x",
            "curl --user ana:V x", "curl --user=ana:V x", "curl -H 'a: b; c' -u ana:V x",
            "Authorization: Bearer V", "authorization: Basic V", "curl -H \"Authorization: Bearer V\" x",
            "{\"Authorization\": \"Bearer V\"}", "{\"Authorization\":\"Bearer V\",\"nome\":\"ana\"}", "Authorization: V",
            "https://pessoa:V@servidor", "postgresql://pessoa:V@servidor:5432/loja", "redis://:V@servidor", "https:/pessoa:V@servidor",
            "https://x.exemplo/?token=V nome=ana", "Server=x;Password=V; User Id=ana", "(token=V)", "a senha: V.",
            "`token=V`, e segue",
            "{\"token.github\": \"V\"}", "{\"password.db\": \"V\"}", "password.prod: V", "password.prod:V", "token.produção = V",
            "senha[prod]=V", "--password.novo V ls", "[\"mysql\", \"--password\", \"V\"]",
            "curl -d \"usa docker para subir\" -u ana:V x", "curl x && docker run y; curl -u ana:V x",
            "sh -c \"curl -u \\\"ana:V\\\" x\"", "curl -u \\\n  ana:V x", "curl -u \"ana maria:V\" x", "curl -u \"ana\":V x",
            "[\"curl\", \"-u\", \"ana:V\"]", "PASSWORD=\"V\"; ls", "sh -c \"mysql --password=\\\"V\\\" && ls\""})
    void escondeCadaForma(String forma) {
        for (String segredo : new String[] {"Inventado77xyz", "ana", "x/y+z=="}) {
            if (!forma.contains(":/") || !segredo.contains("/")) {
                assertThat(esconde(forma.replace("V", segredo))).as(segredo).isEqualTo(forma.replace("V", O));
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"sk,-", "gh,p_", "gh,o_", "gh,s_", "github_,pat_", "gl,pat-", "np,m_", "AK,IA", "AI,za", "xox,b-", "xox,p-"})
    void escondeChaveDePrefixoConhecido(String comeco, String fim) {
        String chave = comeco + fim + "INVENTADO7X9";

        assertThat(esconde("echo " + chave + " | sh")).isEqualTo("echo " + O + " | sh");
        assertThat(esconde("echo x-" + chave + "_copia ls")).isEqualTo("echo x-" + O + ("AK".equals(comeco) ? "_copia" : "") + " ls");
        assertThat(esconde("\"" + chave + "\", e segue")).isEqualTo("\"" + O + "\", e segue");
    }

    @Test
    void skENpmSemNumeroRespeitamOTamanhoDeVinteLetras() {
        String sk19 = "sk" + "-" + "a".repeat(16);
        String sk20 = "sk" + "-" + "a".repeat(17);
        String npm19 = "np" + "m_" + "a".repeat(15);
        String npm20 = "np" + "m_" + "a".repeat(16);

        assertThat(esconde(sk19)).isEqualTo(sk19);
        assertThat(esconde(sk20)).isEqualTo(O);
        assertThat(esconde(npm19)).isEqualTo(npm19);
        assertThat(esconde(npm20)).isEqualTo(O);
    }

    @Test
    void escondeJwtInteiro() {
        String jwt = "ey" + "JhbGci" + ".ey" + "JzdWIi" + ".assina-tura_7";

        assertThat(esconde("echo " + jwt + " fim")).isEqualTo("echo " + O + " fim");
        assertThat(esconde("echo jwt-" + jwt + " a_" + jwt)).isEqualTo("echo jwt-" + O + " a_" + O);
        assertThat(esconde("veja " + jwt + ".")).isEqualTo("veja " + O + ".");
    }

    @Test
    void escondeBlocoDeChavePrivadaMesmoSemOFechamento() {
        String tracos = "-".repeat(5);
        for (String tipo : new String[] {"", "RSA ", "OPENSSH ", "ENCRYPTED "}) {
            String comeco = tracos + "BEGIN " + tipo + "PRIVATE" + " KEY" + tracos + "\nlinha1\nlinha2\n";
            String fim = tracos + "END " + tipo + "PRIVATE" + " KEY" + tracos;
            assertThat(esconde("echo '" + comeco + fim + "' > a")).isEqualTo("echo '" + O + "' > a");
            assertThat(esconde("echo '" + comeco + "resto")).isEqualTo("echo '" + O);
        }
        String publica = tracos + "BEGIN PUBLIC KEY" + tracos + "\nlinha1\n";
        assertThat(esconde(publica)).isEqualTo(publica);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "o login falha com erro 401 depois de renovar o token", "troque a senha amanhã", "a senha, o token e o secret",
            "mvn test -Dtest=TokenTests", "src/Token.java:12: erro na linha", "Token::renova", "senha:", "token = ",
            "token: ...", "git commit -m 'Renova o token' && git push", "docker run -u 1000:1000 imagem",
            "curl https://x.exemplo && docker run -u 1000:1000 imagem", "docker login --password-stdin servidor",
            "comando --password --user ana", "https://servidor:8080/a?b=c", "C:/pasta/a.txt", "ana@exemplo.com: oi", "npm_config_cache",
            "a task sk-learn e o desk-1234567", "os prefixos ghp_ e glpat-", "eyJ sozinho", "password=\"\" mvn test",
            "\"credentials\": {\"nome\": \"ana\"}", "credentials: {\n  \"nome\": \"ana\"\n}", "token.github=\nmvn test",
            "\"token\"=\nmvn test", "token.txt:12-14", "npm_config_strict_ssl=false",
            "curl x && sudo docker run -u 1000:1000 imagem", "keyJson.a.b",
            "src/Token.java:[12,5] erro", "src/token.test.ts:12:5: erro", "curl x -u"})
    void textoComumNaoMuda(String texto) {
        assertThat(esconde(texto)).isEqualTo(texto);
        assertThat(esconde("token: abc123 e segue a frase")).isEqualTo("token: [OCULTO] e segue a frase");
    }

    @Test
    void valorComprido() {
        assertThat(esconde("--password Inventado77 && mysql -pInventado77; echo Inventado77x"))
                .isEqualTo("--password [OCULTO] && mysql -p[OCULTO]; echo [OCULTO]x");
        assertThat(esconde("tokens: [1, \"Inventado77\"]; echo Inventado77 1")).isEqualTo("tokens: [OCULTO]; echo [OCULTO] 1");
        assertThat(esconde("echo Inventado77 && TOKEN=Inventado77; ls")).isEqualTo("echo [OCULTO] && TOKEN=[OCULTO]; ls");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "TOKENS=(\"Inventado77xyz\" \"Outro88abc\") && echo Inventado77xyz Outro88abc # TOKENS=[OCULTO] && echo [OCULTO] [OCULTO]",
            "{\"tokens\": {\"Inventado77xyz\", \"Outro88abc\"}} && echo Inventado77xyz # {\"tokens\": [OCULTO]} && echo [OCULTO]"})
    void valorCompridoEmListaComParentesesOuChavesEscondeRepeticoes(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "https://ana:8080/abc@servidor/api # https://ana:[OCULTO]@servidor/api",
            "http://ana:3000/abc@db/api # http://ana:[OCULTO]@db/api",
            "https://ana:80/abc@servidor/api # https://ana:[OCULTO]@servidor/api",
            "https://ana:443/abc@servidor/api # https://ana:[OCULTO]@servidor/api"})
    void senhaDeEnderecoQueComecaComPortaEServidorSemPontoEEscondida(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "kubectl create secret generic s --from-literal=\"password=a b\" # kubectl create secret generic s --from-literal=\"password=[OCULTO]\"",
            "docker build --build-arg=\"API_KEY=a b\" . # docker build --build-arg=\"API_KEY=[OCULTO]\" .",
            "helm upgrade app chart --set=\"password=a b\" # helm upgrade app chart --set=\"password=[OCULTO]\"",
            "terraform apply -var=\"db_password=a b\" # terraform apply -var=\"db_password=[OCULTO]\""})
    void opcaoComIgualEValorComEspacoEntreAspasEscondeInteiro(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    @Test
    void blocoYamlComComentarioNaIndicacaoEscondeOValor() {
        assertThat(esconde("password: | # segredo\n  Inventado77xyz\nnome: ana"))
                .isEqualTo("password: | # segredo\n  [OCULTO]\nnome: ana");
    }

    @Test
    void valorCurtoSoNaPosicaoReconhecida() {
        assertThat(esconde("--password ana /home/ana")).isEqualTo("--password [OCULTO] /home/ana");
        assertThat(esconde("token=abc1234 abc1234")).isEqualTo("token=[OCULTO] abc1234");
        assertThat(esconde("token=somenteletras somenteletras")).isEqualTo("token=[OCULTO] somenteletras");
        assertThat(esconde("token=1234567890 1234567890")).isEqualTo("token=[OCULTO] 1234567890");
        assertThat(esconde("token=abcd1234 abcd1234")).isEqualTo("token=[OCULTO] [OCULTO]");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "password=\"abc\\\"resto\" ls # password=\"[OCULTO]\" ls",
            "password='abc\\'resto' ls # password='[OCULTO]' ls",
            "password=\"abc\\\\\" ls # password=\"[OCULTO]\" ls",
            "password=\"abc && x; y\" ls # password=\"[OCULTO]\" ls",
            "password=\"abc\"'resto' ls # password=\"[OCULTO]' ls",
            "password=ab\"c\\\" d\"ef ls # password=[OCULTO] ls",
            "password=\"abc\"\"d\\\" e\" ls # password=\"[OCULTO]\" ls",
            "password=\"abc\"\\$x ls # password=\"[OCULTO] ls",
            "password='abc\\' ls # password='[OCULTO]' ls",
            "password=\"abc\\\\\\\" d\" ls # password=\"[OCULTO]\" ls",
            "echo \"senha=\" && ls \"a b\" # echo \"senha=\" && ls \"a b\"",
            "password=ab\"cd # password=[OCULTO]",
            "curl -uana:abc,d:e x # curl -uana:[OCULTO] x",
            "password=ab\"c d\"ef ls # password=[OCULTO] ls",
            "password=ab\\ cd ls # password=[OCULTO] ls",
            "password=ab&cd # password=[OCULTO]",
            "password=ab;cd # password=[OCULTO]",
            "senha: ab;cd|ef&gh e segue # senha: [OCULTO] e segue",
            "SENHA=abc; rm -rf x # SENHA=[OCULTO]; rm -rf x",
            "SENHA=abc;rm -rf x # SENHA=[OCULTO];rm -rf x",
            "SENHA=abc;python3 x.py # SENHA=[OCULTO];python3 x.py",
            "SENHA=abc && mvn test # SENHA=[OCULTO] && mvn test",
            "SENHA=abc&&mvn test # SENHA=[OCULTO]&&mvn test",
            "SENHA=abc||ls # SENHA=[OCULTO]||ls",
            "SENHA=abc & ls # SENHA=[OCULTO] & ls",
            "SENHA=abc|sh -x # SENHA=[OCULTO]|sh -x",
            "echo \"senha=abc\"; ls # echo \"senha=[OCULTO]\"; ls",
            "password=\"abc sem fim # password=\"[OCULTO]",
            "password=\"abc\\\"def\\\"ghi\" && ls # password=\"[OCULTO]\" && ls",
            "password=ab\"cd; rm -rf x # password=[OCULTO]; rm -rf x",
            "password=ab&xy; ls # password=[OCULTO]; ls",
            "password=ab;xy && ls # password=[OCULTO] && ls",
            "password=ab&xy && ls # password=[OCULTO] && ls",
            "password=ab;xy ls # password=[OCULTO] ls",
            "password=ab|xy | sh -x # password=[OCULTO] | sh -x",
            "senha: abc;rm -rf x # senha: [OCULTO];rm -rf x",
            "echo \"senha=abc\";meu-comando x # echo \"senha=[OCULTO]\";meu-comando x",
            "password=\"abc\"-resto ls # password=\"[OCULTO] ls",
            "password={!@%abc} ls # password=[OCULTO] ls",
            "password={\"abc ls # password=[OCULTO] ls",
            "password=[abc ls # password=[OCULTO] ls",
            "password='a'\\''b c' ls # password='[OCULTO]' ls",
            "https://ana:a@b/c@servidor/x ls # https://ana:[OCULTO]@servidor/x ls",
            "password={abc123} # password=[OCULTO]",
            "password={abc # password=[OCULTO]"})
    void escondeOValorInteiroSemEngolirOComandoSeguinte(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    /**
     * O mesmo trecho pede respostas diferentes conforme as aspas que já estavam abertas antes dele: nenhum padrão que olhe só
     * em volta da forma acerta os dois lados.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "password=ab\" cd\" ls # password=[OCULTO]\" ls # password=[OCULTO]\" cd\" ls",
            "curl -d \"; docker \" -"
                    + "u ana:abc x # curl -d \"; docker \" -"
                    + "u ana:[OCULTO] x # curl -d \"; docker \" -"
                    + "u ana:abc x"})
    void asAspasDeForaMudamOndeOSegredoTermina(String trecho, String sozinho, String depoisDeAspas) {
        assertThat(esconde(trecho)).isEqualTo(sozinho);
        assertThat(esconde("echo \"" + trecho)).isEqualTo("echo \"" + depoisDeAspas);
    }

    /** Pôr aspas numa palavra não muda o que o terminal entende dela. */
    @ParameterizedTest
    @ValueSource(strings = {"mysql \"--password\" \"V\" loja", "mysql '--password' V loja", "mysql \"--password=V\" loja",
            "sh -c \"mysql \\\"--password\\\" \\\"V\\\" loja\"", "terraform -password V x", "[mysql, --password, V, loja]",
            "args:\n  - --password\n  - V\n  - loja", "args:\n  - \"-u\"\n  - x",
            "curl \"-u\" \"ana:V\" x", "curl '-u' ana:V x", "curl -4u ana:V x", "curl -s6u ana:V x", "curl \"-uana:V\" x",
            "curl \"--user=ana:V\" x", "curl -u ana:\"V\" x", "curl -u'ana:V' x", "curl -u \"ana\":\"V\" x", "[curl, -u, ana:V, x]",
            "args:\n  - curl\n  - -u\n  - ana:V", "curl -d \"x\\\\\" -d \";docker \" -u ana:V x", "curl -d 'x\\' -d ';docker ' -u ana:V x",
            "curl -d \"it's\" -d '; docker ' -u ana:V x", "sh -c 'curl -d \"; docker x\" -u \"ana:V\"' && ls",
            "cfg[token]=V", "cfg['token'] = V", "cfg[token][0]=V", "cfg[token].novo: V", "([password]=V [b]=c)",
            "tokens:\n  - V\n  - \"V\"\nnome: ana", "password: |\n  V\nnome: ana", "\"Senha do banco\": \"V\"",
            "X=\"$(curl -u \"ana:V\" x)\" ls", "token[]=V x", "?a%5Btoken%5D=V x", "TOKEN ?= V",
            "x.setHeader(\"Authorization\", \"Bearer V\")", "curl.exe -u ana:V x", "curl -H \"X-Api-Key: V\" x",
            "docker run -e \"SENHA=V\" x", "psql \"postgresql://ana:V@servidor/loja\""})
    void asAspasDaPalavraNaoMudamOSegredo(String forma) {
        for (String segredo : new String[] {"Inventado77xyz", "zeca"}) {
            assertThat(esconde(forma.replace("V", segredo))).as(segredo).isEqualTo(forma.replace("V", O));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"mysql \"--password=V W\" loja", "{\"env\": [\"TOKEN=V W\", \"X=1\"]}",
            "docker run -e \"SENHA=V W\" x", "curl -H \"X-Api-Key: V W\" x",
            "curl \"-" + "uana:V W\" x", "curl -H 'Authorization: Outro V W' x", "curl -" + "u 'ana:V W' x",
            "curl -d \"nome=ana&senha=V W\" x"})
    void naPalavraEntreAspasOSegredoTemEspacos(String forma) {
        String esperado = forma.replace("Outro V", "V").replace("V W", O);
        assertThat(esconde(forma.replace("V", "abc").replace("W", "def"))).isEqualTo(esperado);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "https://ana:/abc@servidor/api # https://ana:[OCULTO]@servidor/api",
            "postgresql://ana:?abc@servidor/loja # postgresql://ana:[OCULTO]@servidor/loja",
            "postgresql://ana:123/abc@servidor:5432/loja # postgresql://ana:[OCULTO]@servidor:5432/loja",
            "https://ana:123/abc@servidor/api # https://ana:[OCULTO]@servidor/api",
            "https://ana:8080/abc@servidor.exemplo/api # https://ana:[OCULTO]@servidor.exemplo/api",
            "'https://ana:abc\"d@servidor' ls # 'https://ana:[OCULTO]@servidor' ls",
            "\"postgresql://ana:abc'd@servidor/loja\" ls # \"postgresql://ana:[OCULTO]@servidor/loja\" ls",
            "{\"a\":\"http://localhost:8080/@x/y\",\"b\":\"c@d\"} # {\"a\":\"http://localhost:[OCULTO]@x/y\",\"b\":\"c@d\"}",
            "http://a.exemplo:3000/@x/y@1.2.3 # http://a.exemplo:[OCULTO]@1.2.3",
            "https://servidor:8080/a@b # https://servidor:[OCULTO]@b",
            "https://ana@a.exemplo:abc@servidor/x # https://ana@a.exemplo:[OCULTO]@servidor/x"})
    void senhaDeEnderecoVaiAteAUltimaArroba(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    @Test
    void aspasSemFimEscondemSoAPropriaLinha() {
        assertThat(esconde("senha=\"abc def\nmvn test")).isEqualTo("senha=\"[OCULTO]\nmvn test");
    }

    @Test
    void listaDeSegredosEEscondidaInteira() {
        assertThat(esconde("{\"tokens\": [\"abc\", \"def\"], \"nome\": \"ana\"}"))
                .isEqualTo("{\"tokens\": [OCULTO], \"nome\": \"ana\"}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\n  \"abc\",\n  \"def\"\n]", "[\"a]b\", \"def\"]", "['a]b', ['def'], 'ghi']", "[{\"nome\": \"x\"}, \"def\"]",
            "[abc, def]", "[]", "(\"a b\" \"def\")", "(abc def)", "{\"a b\", \"def\"}"})
    void listaEEscondidaAteOColcheteQueAFecha(String lista) {
        String esperado = "{\"tokens\": [OCULTO], \"nome\": \"ana\"}";
        assertThat(esconde("{\"tokens\": " + lista + ", \"nome\": \"ana\"}")).isEqualTo(esperado);
    }

    @Test
    void listaCompridaOuSemFimNaoDeixaNadaAMostra() {
        String comprida = "[" + "\"abc\", ".repeat(20_000) + "\"def\"]";
        assertThat(esconde("tokens: " + comprida + "\nls")).isEqualTo("tokens: [OCULTO]\nls");
        assertThat(esconde("tokens: [\n  \"abc\",\n  \"def\",\n")).isEqualTo("tokens: [OCULTO]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[123, \"V\"]", "[true, \"V\"]", "[null, \"V\"]", "[1,2,\"V\"]", "[a, \"V\"]"})
    void listaQueComecaSemAspasEEscondidaInteira(String lista) {
        assertThat(esconde("{\"tokens\": " + lista.replace("V", "Inventado77xyz") + ", \"nome\": \"ana\"}"))
                .isEqualTo("{\"tokens\": [OCULTO], \"nome\": \"ana\"}");
    }

    @Test
    void listaCompridaQueComecaPorNumeroNaoVazaOSegredoNoFim() {
        String segredo = "Inventado77xyz";
        String comprida = "[" + "1, ".repeat(400) + "\"" + segredo + "\"]";

        assertThat(esconde("tokens: " + comprida + "\nls")).isEqualTo("tokens: [OCULTO]\nls");
    }

    @ParameterizedTest
    @ValueSource(strings = {"cfg[token]=V", "env[DB_PASSWORD]=V", "cfg[password]: V"})
    void nomeEmColcheteSemAspasEscondeOValor(String forma) {
        assertThat(esconde(forma.replace("V", "Inventado77xyz"))).isEqualTo(forma.replace("V", O));
        assertThat(esconde(forma.replace("V", "ana") + " /home/ana")).isEqualTo(forma.replace("V", O) + " /home/ana");
    }

    @Test
    void barraDuplaAntesDaAspaEncerraTextoDoCurl() {
        String comando = "curl -d \"a\\\\\" && docker run -u 1000:1000 imagem";

        assertThat(esconde(comando)).isEqualTo(comando);
    }

    @Test
    void numCaminhoABarraEncerraOSegredo() {
        assertThat(TextoSeguro.deCaminho(new TextoCru("/home/ana/DB_PASSWORD=abc/loja")).valor())
                .isEqualTo("/home/ana/DB_PASSWORD=[OCULTO]/loja");
    }

    @Test
    void soATrocaDeSegredosCriaTextoSeguro() {
        assertThat(TextoSeguro.class.getDeclaredConstructors()).extracting(Constructor::getModifiers)
                .allMatch(Modifier::isPrivate);
        assertThat(Modifier.isFinal(TextoSeguro.class.getModifiers())).isTrue();
    }

    private static String esconde(String texto) {
        return TextoSeguro.de(new TextoCru(texto)).valor();
    }

    /** Cada um destes já vazou, ou quase, quando a máscara abria exceção para o que parecia comum. O ⏎ é a quebra de linha. */
    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "- --password⏎- V W⏎- c # - --password⏎- O⏎- c",
            "- TOKEN=V W⏎- b # - TOKEN=O⏎- b",
            "password:⏎  V W⏎⏎  V⏎nome: ana # password:⏎  O⏎⏎  O⏎nome: ana",
            "tokens:⏎- \"V⏎ W\"⏎nome: ana # tokens:⏎- \"O\"⏎nome: ana",
            "X=\"$(cat <<F⏎tokens:⏎  - \"V\"⏎  - W⏎F⏎)\" ls # X=\"$(cat <<F⏎tokens:⏎  - \"O\"⏎  - O⏎F⏎)\" ls",
            "(\"Authorization\",⏎  \"Bearer V\") # (\"Authorization\",⏎  \"Bearer O\")",
            "TOKENS=(\"\" \"V 77xyz a\"); echo V 77xyz a # TOKENS=O; echo O",
            "echo \" senha=V W\" ls # echo \" senha=O\" ls",
            "curl -d \"usa curl\" -d \"; docker \" -u ana:V x # curl -d \"usa curl\" -d \"; docker \" -u ana:O x",
            "curl -d docker -u ana:V x # curl -d docker -u ana:O x",
            "C:/bin\\curl.exe -u ana:V x # C:/bin\\curl.exe -u ana:O x",
            "curl x; sudo docker run -u 1000:1000 b # curl x; sudo docker run -u 1000:1000 b"})
    void escondeAteAFronteiraCerta(String cru, String esperado) {
        String texto = cru.replace("⏎", "\n").replace("V", "abc").replace("W", "def");
        assertThat(esconde(texto)).isEqualTo(esperado.replace("⏎", "\n").replaceAll("\\bO\\b", O));
    }

    /** O comentário depois de "|" fica à vista só se não puder trazer outro segredo. */
    @Test
    void segredoNoComentarioDoBlocoTambemSome() {
        assertThat(esconde("password: | # token=abc\n  def\nnome: ana")).isEqualTo("password: | " + O + "\n  " + O + "\nnome: ana");
        assertThat(esconde("password: # abc\n  def\nnome: ana")).isEqualTo("password: " + O + "\n  " + O + "\nnome: ana");
    }

    /** Aspas simples escapadas no terminal ({@code '\''}) não encerram o texto nem o segredo. */
    @ParameterizedTest
    @CsvSource(delimiter = '#', quoteCharacter = '~', value = {
            "psql 'postgresql://ana:V'\\''W@servidor/loja' # psql 'postgresql://ana:[OCULTO]@servidor/loja'",
            "sh -c 'psql \"postgresql://ana:V'\\''W@servidor/loja\"' # sh -c 'psql \"postgresql://ana:[OCULTO]@servidor/loja\"'",
            "curl 'https://ana:V'\\''W@servidor/api' # curl 'https://ana:[OCULTO]@servidor/api'",
            "sh -c 'curl -u \"ana:V'\\''W\" https://x.exemplo' # sh -c 'curl -u \"ana:[OCULTO]\" https://x.exemplo'",
            "sh -c 'echo \"{\\\"password\\\": \\\"V'\\''W\\\"}\"' # sh -c 'echo \"{\\\"password\\\": \\\"[OCULTO]\\\"}\"'"})
    void aspaSimplesEscapadaNoShellNaoVazaOSegredo(String cru, String esperado) {
        assertThat(esconde(cru.replace("V", "abc").replace("W", "def"))).isEqualTo(esperado);
    }

    @Test
    void segredoEntreAspasNoComecoDeOutroComandoNaoEngoleOProximoNemVazaRepeticao() {
        assertThat(esconde("sh -c 'password=\"abc\\\"resto\" && ls'"))
                .isEqualTo("sh -c 'password=\"[OCULTO]\" && ls'");
        assertThat(esconde("sh -c \"password=\\\"abc\\\\\\\"resto\\\" && ls\""))
                .isEqualTo("sh -c \"password=\\\"[OCULTO]\\\" && ls\"");
        assertThat(esconde("sh -c 'PASSWORD=\"" + SEGREDO + "\" && mvn test' && echo " + SEGREDO))
                .isEqualTo("sh -c 'PASSWORD=\"[OCULTO]\" && mvn test' && echo [OCULTO]");
        assertThat(esconde("sh -c \"PASSWORD=\\\"" + SEGREDO + "\\\" && mvn test\" && echo " + SEGREDO))
                .isEqualTo("sh -c \"PASSWORD=\\\"[OCULTO]\\\" && mvn test\" && echo [OCULTO]");
    }

    @Test
    void repeticaoDeSegredoCompridoEscondidoAMaisNaoVaza() {
        assertThat(esconde("curl -d \"token=" + SEGREDO + "&nome=ana\" x && echo " + SEGREDO))
                .doesNotContain(SEGREDO);
        assertThat(esconde("echo \"Server=db;Password=" + SEGREDO + ";User=ana\" && echo " + SEGREDO))
                .doesNotContain(SEGREDO);
        assertThat(esconde("sh -c \"TOKEN=" + SEGREDO + " && mvn test\" && echo " + SEGREDO))
                .doesNotContain(SEGREDO);
    }
}
