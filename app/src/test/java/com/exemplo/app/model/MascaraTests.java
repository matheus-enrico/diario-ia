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
            "senha=V", "password=V", "passwd=V", "pwd=V", "secret=V", "token=V", "api_key=V", "apikey=V", "access_key=V", "private_key=V",
            "client_secret=V", "credential=V", "credentials: V", "X-Api-Key: V", "apiKey: V", "DB_PASSWORD=V",
            "export Minha_Senha_Nova=V", "spring.datasource.password=V", "token.github=V", "password:V", "password: V", "password = V",
            "password=\"V\"", "password='V'", "password: `V`", "{\"password\": \"V\"}", "{\"password\":\"V\",\"nome\":\"ana\"}",
            "{'senha': 'V'}", "{\"token\":\n  \"V\"}", "config[\"password\"] = \"V\"", "{password:V, nome:ana}", "--password V",
            "--password=V", "--token=V", "--token \"V\"", "--db-password 'V' --user ana", "--password \\\n  V",
            "curl -u ana:V https://x.exemplo", "curl -u 'ana:V' x", "/usr/bin/curl -sSu ana:V x", "curl -uana:V x", "curl --user ana:V x",
            "curl --user=ana:V x", "curl -H 'a: b; c' -u ana:V x", "Authorization: Bearer V", "authorization: Basic V",
            "curl -H \"Authorization: Bearer V\" x", "{\"Authorization\": \"Bearer V\"}",
            "{\"Authorization\":\"Bearer V\",\"nome\":\"ana\"}", "Authorization: V", "https://pessoa:V@servidor",
            "postgresql://pessoa:V@servidor:5432/loja", "redis://:V@servidor", "https:/pessoa:V@servidor",
            "https://x.exemplo/?token=V nome=ana", "Server=x;Password=V; User Id=ana", "(token=V)", "a senha: V.", "`token=V`, e segue",
            "{\"token.github\": \"V\"}", "{\"password.db\": \"V\"}", "password.prod: V", "password.prod:V", "token.produção = V",
            "senha[prod]=V", "--password.novo V ls", "curl -d \"usa docker para subir\" -u ana:V x",
            "curl x && docker run y; curl -u ana:V x", "curl -u \\\n  ana:V x", "curl -u \"ana maria:V\" x", "PASSWORD=\"V\"; ls"})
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

    /** No exemplo, K é uma chave de cada prefixo ou um JWT. O que vem colado antes não é letra da chave. */
    @ParameterizedTest
    @ValueSource(strings = {"curl \"https://x.exemplo/?volta=y%3Fid%3DK\"", "curl \"https://x.exemplo/?cab=Bearer%20K\"", "ferramenta -pK loja",
            "echo 'a\\u003dK'", "echo 'a\\x3dK'", "echo '\\033[1mK'"})
    void chaveDepoisDeCodigoOuDeOpcaoCurtaEEscondida(String forma) {
        for (String comeco : new String[] {"sk" + "-", "np" + "m_", "gh" + "p_", "gl" + "pat-", "AK" + "IA", "ey" + "J1.ey" + "J2."}) {
            assertThat(esconde(forma.replace("K", comeco + "INVENTADO7X9"))).isEqualTo(forma.replace("K", O));
        }
    }

    @Test
    void escondeBlocoDeChavePrivadaMesmoSemOFechamento() {
        String tracos = "-".repeat(5);
        for (String tipo : new String[] {"", "RSA ", "OPENSSH ", "ENCRYPTED "}) {
            String comeco = tracos + "BEGIN " + tipo + "PRIVATE" + " KEY" + tracos + "\nlinha1\nlinha2\n";
            String fim = tracos + "END " + tipo + "PRIVATE" + " KEY" + tracos;
            assertThat(esconde("echo '" + comeco + fim + "' > a")).isEqualTo("echo '" + O + "' > a");
            assertThat(esconde("cat " + comeco + "resto")).isEqualTo("cat " + O);
            // As aspas não fecham: não há certeza de onde a chave termina.
            assertThat(esconde("echo '" + comeco + "resto")).isEqualTo(O);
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
            "src/Token.java:[12,5] erro", "src/token.test.ts:12:5: erro", "curl x -u",
            "docker run -v $(pwd):/app imagem", "docker run -v \"$(pwd):/app\" imagem", "docker run -v \"$(pwd)\":/app imagem",
            "docker run -v \"$(pwd)/a\":/app imagem", "docker run -v `pwd`:/app imagem", "docker run -v \"`pwd`\":/app imagem",
            "docker run -v $PWD:/app imagem", "docker run -v \"$PWD:/app\" imagem", "docker run -v \"$PWD\":/app imagem",
            "docker run -v \"${PWD}\":/app imagem", "docker run -v $PWD:$PWD imagem", "docker run -v \"$(cd a && pwd)\":/app imagem",
            "pytest tests/test_highs_and_lows.py", "python daily_highs_chart.py", "cat laughs_count.txt", "a cask-1234567",
            "**Senha:**", "**Token:** ", "psql --no-password loja", "adduser --disabled-password ana"})
    void textoComumNaoMuda(String texto) {
        assertThat(esconde(texto)).isEqualTo(texto);
        assertThat(esconde("token: abc123 e segue a frase")).isEqualTo("token: [OCULTO] e segue a frase");
    }

    @Test
    void prefixoDeChaveNoMeioDoNomeDeUmArquivoNaoMuda() {
        String caminho = "/home/ana/loja/daily_highs_chart.py";

        assertThat(TextoSeguro.deCaminho(new TextoCru(caminho)).valor()).isEqualTo(caminho);
    }

    /** No exemplo, P é a pasta atual: ler a variável ou chamar o comando nunca é dar nome a uma senha. */
    @ParameterizedTest
    @ValueSource(strings = {"[ P = /x ]", "[ \"P\" = \"/x\" ]", "[ 'a' = 'b' ] || [ \"P\" == \"/x\" ]", "[[ P == /x* ]]", "[ \"P\" != \"/x\" ]",
            "[ \"P\"=\"/x\" ]", "test \"P\" = \"/x\" && ls", "if [ \"P\" = \"/x\" ]; then ls; fi", "[ \"P/a\" = \"/x/a\" ]",
            "echo P: ok", "docker run -v \"P\":/app imagem", "sh -c '[ \"P\" = \"/x\" ] && ls'"})
    void lerAPastaAtualNaoEscondeNada(String forma) {
        for (String pasta : new String[] {"$PWD", "${PWD}", "$OLDPWD", "${OLDPWD}", "$(pwd)", "$(pwd -P)"}) {
            String comando = forma.replace("P", pasta);
            assertThat(esconde(comando)).isEqualTo(comando);
        }
        assertThat(esconde("[ \"`pwd`\" = \"/x\" ]")).isEqualTo("[ \"`pwd`\" = \"/x\" ]");
        assertThat(esconde("[ \"$PWD-a\" = \"/x-a\" ]")).isEqualTo("[ \"$PWD-a\" = \"/x-a\" ]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pwd=V", "pwd: V", "PWD=V", "DB_PWD=V", "$pwd = V", "$DB_PWD: V", "$DB_PWD = \"V\"",
            "`pwd`: V", "$PWD-token=V", "test \"$PWD\" = /x && PWD=V", "$(mysql --pwd V)"})
    void pwdQueNaoEAPastaAtualEscondeOValor(String forma) {
        assertThat(esconde(forma.replace("V", "zeca"))).isEqualTo(forma.replace("V", O));
    }

    /** Negrito, itálico e código do Markdown em volta do nome, com o sinal dentro ou fora. */
    @ParameterizedTest
    @ValueSource(strings = {"**Senha:** V", "**Senha**: V", "*Senha:* V", "*Senha*: V", "__Senha:__ V", "__Senha__: V", "_Senha:_ V",
            "_Senha_: V", "`Senha:` V", "`Senha`: V", "**`Senha`**: V", "**`Senha:`** V", "**Sua senha:** V", "**Authorization:** Bearer V",
            "o banco: **Senha:** V e segue"})
    void nomeComMarcacaoDeMarkdownEscondeSoOValor(String forma) {
        assertThat(esconde(forma.replace("V", "zeca"))).isEqualTo(forma.replace("V", O));
    }

    @Test
    void asteriscoQueNaoAbriuAntesDoNomeEOValor() {
        assertThat(esconde("ls token:* x")).isEqualTo("ls token:[OCULTO] x");
    }

    /** Em "abc\nInventado77", o "n" é da quebra de linha, e não do segredo que se repete depois. */
    @Test
    void segredoDepoisDeQuebraDeLinhaEscritaComLetrasSomeOndeSeRepete() {
        for (String quebra : new String[] {"\\n", "\\r"}) {
            assertThat(esconde("password=\"abc" + quebra + "Inventado77\" && echo Inventado77"))
                    .isEqualTo("password=\"[OCULTO]\" && echo [OCULTO]");
        }
    }

    /** Separadas, as palavras são curtas demais para sumir na repetição; o valor inteiro, não. */
    @Test
    void segredoDePalavrasCurtasSomeInteiroOndeSeRepete() {
        assertThat(esconde("password=\"ana 1234\" && echo \"ana 1234\"")).isEqualTo("password=\"[OCULTO]\" && echo \"[OCULTO]\"");
    }

    /** O terminal junta as aspas vazias com o que vem colado, mesmo que comece com um espaço. */
    @Test
    void aspasVaziasColadasEmOutrasNaoSaoValorVazio() {
        assertThat(esconde("password=\"\"' ana 1234' ls")).isEqualTo(O);
    }

    @Test
    void valorComprido() {
        assertThat(esconde("--password Inventado77 && mysql -pInventado77; echo Inventado77x"))
                .isEqualTo("--password [OCULTO] && mysql -p[OCULTO]; echo [OCULTO]x");
        assertThat(esconde("echo Inventado77 && TOKEN=Inventado77; ls")).isEqualTo("echo [OCULTO] && TOKEN=[OCULTO]; ls");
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

    /** Aspas dentro de aspas ou escapadas, YAML de várias linhas e lista: não se tenta entender, some o texto inteiro. */
    @ParameterizedTest
    @ValueSource(strings = {
            "curl -d \"{\\\"password\\\":\\\"V\\\"}\" x", "[\"mysql\", \"--password\", \"V\"]", "sh -c \"curl -u \\\"ana:V\\\" x\"",
            "curl -u \"ana\":V x", "[\"curl\", \"-u\", \"ana:V\"]", "sh -c \"mysql --password=\\\"V\\\" && ls\"",
            "sh -c \"mysql \\\"--password\\\" \\\"V\\\" loja\"", "[mysql, --password, V, loja]", "args:\n  - --password\n  - V\n  - loja",
            "curl -u ana:\"V\" x", "curl -u \"ana\":\"V\" x", "[curl, -u, ana:V, x]", "args:\n  - curl\n  - -u\n  - ana:V",
            "curl -d \"x\\\\\" -d \";docker \" -u ana:V x", "curl -d 'x\\' -d ';docker ' -u ana:V x",
            "curl -d \"it's\" -d '; docker ' -u ana:V x", "sh -c 'curl -d \"; docker x\" -u \"ana:V\"' && ls", "([password]=V [b]=c)",
            "tokens:\n  - V\n  - \"V\"\nnome: ana", "password: |\n  V\nnome: ana", "X=\"$(curl -u \"ana:V\" x)\" ls",
            "x.setHeader(\"Authorization\", \"Bearer V\")", "{\"env\": [\"TOKEN=V W\", \"X=1\"]}", "curl -d \"nome=ana&senha=V W\" x",
            "- --password⏎- V W⏎- c", "- TOKEN=V W⏎- b", "password:⏎  V W⏎⏎  V⏎nome: ana", "tokens:⏎- \"V⏎ W\"⏎nome: ana",
            "X=\"$(cat <<F⏎tokens:⏎  - \"V\"⏎  - W⏎F⏎)\" ls", "(\"Authorization\",⏎  \"Bearer V\")",
            "TOKENS=(\"\" \"V 77xyz a\"); echo V 77xyz a", "echo \" senha=V W\" ls", "password: | # segredo\n  V\nnome: ana",
            "password: | # token=abc\n  V\nnome: ana", "password: # abc\n  V\nnome: ana",
            "{\"tokens\": [\"V\", \"def\"], \"nome\": \"ana\"}", "tokens: [\n  \"V\",\n  \"def\",\n", "tokens: [1, \"V\"]; echo V 1",
            "psql 'postgresql://ana:V'\\''W@servidor/loja'", "sh -c 'psql \"postgresql://ana:V'\\''W@servidor/loja\"'",
            "curl 'https://ana:V'\\''W@servidor/api'", "sh -c 'curl -u \"ana:V'\\''W\" https://x.exemplo'",
            "sh -c 'echo \"{\\\"password\\\": \\\"V'\\''W\\\"}\"'", "sh -c 'password=\"V\\\"resto\" && ls'",
            "sh -c \"password=\\\"V\\\\\\\"resto\\\" && ls\"", "sh -c 'SENHA=\"V\" && mvn test' && echo V",
            "sh -c \"SENHA=\\\"V\\\" && mvn test\" && echo V", "senha=\"V def\nmvn test", "{\"senha\":\nV}", "password=ab\" cd\" ls",
            "TOKENS=(\"V\" \"Outro88abc\") && echo V Outro88abc", "{\"tokens\": {\"V\", \"Outro88abc\"}} && echo V"})
    void textoDificilComSegredoSomeInteiro(String forma) {
        for (String segredo : new String[] {"Inventado77xyz", "zeca"}) {
            assertThat(esconde(forma.replace("⏎", "\n").replace("V", segredo).replace("W", "def"))).as(segredo).isEqualTo(O);
        }
    }

    /** O que vem colado pode ser o resto do segredo ou outra coisa, e nada diz qual dos dois. */
    @ParameterizedTest
    @ValueSource(strings = {
            "password=\"abc\\\"resto\" ls", "password='abc\\'resto' ls", "password=\"abc\\\\\" ls", "password=\"abc\"'resto' ls",
            "password=ab\"c\\\" d\"ef ls", "password=\"abc\"\"d\\\" e\" ls", "password=\"abc\"\\$x ls", "password='abc\\' ls",
            "password=\"abc\\\\\\\" d\" ls", "password=ab\"cd", "curl -uana:abc,d:e x", "password=ab\"c d\"ef ls", "password=ab\\ cd ls",
            "password=ab&cd", "password=ab;cd", "senha: ab;cd|ef&gh e segue", "SENHA=abc;rm -rf x", "SENHA=abc;python3 x.py",
            "SENHA=abc|sh -x", "password=\"abc sem fim", "password=\"abc\\\"def\\\"ghi\" && ls", "password=ab\"cd; rm -rf x",
            "password=ab&xy; ls", "password=ab;xy && ls", "password=ab&xy && ls", "password=ab;xy ls", "password=ab|xy | sh -x",
            "senha: abc;rm -rf x", "password=\"abc\"-resto ls", "password={!@%abc} ls", "password={\"abc ls", "password=[abc ls",
            "password='a'\\''b c' ls", "password={abc123}", "password={abc", "'https://ana:abc\"d@servidor' ls",
            "\"postgresql://ana:abc'd@servidor/loja\" ls", "<a>curl -u ana:abc</a>",
            "basic x; curl -H 'Authorization: Bearer ab\"cd' y", "token authorization: ab;cd", "bearer authorization: \"abc",
            "Token novo\nAuthorization: Bearer ab,cd"})
    void semCertezaDeOndeOSegredoTerminaSomeOTextoInteiro(String cru) {
        assertThat(esconde(cru)).isEqualTo(O);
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
            "password=\"abc && x; y\" ls # password=\"[OCULTO]\" ls",
            "echo \"senha=\" && ls \"a b\" # echo \"senha=\" && ls \"a b\"",
            "SENHA=abc; rm -rf x # SENHA=[OCULTO]; rm -rf x",
            "SENHA=abc && mvn test # SENHA=[OCULTO] && mvn test",
            "SENHA=abc&&mvn test # SENHA=[OCULTO]&&mvn test",
            "SENHA=abc||ls # SENHA=[OCULTO]||ls",
            "SENHA=abc & ls # SENHA=[OCULTO] & ls",
            "echo \"senha=abc\"; ls # echo \"senha=[OCULTO]\"; ls",
            "echo \"senha=abc\";meu-comando x # echo \"senha=[OCULTO]\";meu-comando x",
            "https://ana:a@b/c@servidor/x ls # https://ana:[OCULTO]@servidor/x ls"})
    void escondeOValorInteiroSemEngolirOComandoSeguinte(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    /** Pôr aspas numa palavra não muda o que o terminal entende dela. */
    @ParameterizedTest
    @ValueSource(strings = {
            "mysql \"--password\" \"V\" loja", "mysql '--password' V loja", "mysql \"--password=V\" loja", "terraform -password V x",
            "args:\n  - \"-u\"\n  - x", "curl \"-u\" \"ana:V\" x", "curl '-u' ana:V x", "curl -4u ana:V x", "curl -s6u ana:V x",
            "curl \"-uana:V\" x", "curl \"--user=ana:V\" x", "curl -u'ana:V' x", "cfg[token]=V", "cfg['token'] = V", "cfg[token][0]=V",
            "cfg[token].novo: V", "\"Senha do banco\": \"V\"", "token[]=V x", "?a%5Btoken%5D=V x", "TOKEN ?= V", "curl.exe -u ana:V x",
            "curl -H \"X-Api-Key: V\" x", "docker run -e \"SENHA=V\" x", "psql \"postgresql://ana:V@servidor/loja\""})
    void asAspasDaPalavraNaoMudamOSegredo(String forma) {
        for (String segredo : new String[] {"Inventado77xyz", "zeca"}) {
            assertThat(esconde(forma.replace("V", segredo))).as(segredo).isEqualTo(forma.replace("V", O));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "mysql \"--password=V W\" loja", "docker run -e \"SENHA=V W\" x", "curl -H \"X-Api-Key: V W\" x", "curl \"-" + "uana:V W\" x",
            "curl -H 'Authorization: Outro V W' x", "curl -" + "u 'ana:V W' x"})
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
            "{\"a\":\"http://localhost:8080/@x/y\",\"b\":\"c@d\"} # {\"a\":\"http://localhost:[OCULTO]@x/y\",\"b\":\"c@d\"}",
            "http://a.exemplo:3000/@x/y@1.2.3 # http://a.exemplo:[OCULTO]@1.2.3",
            "https://servidor:8080/a@b # https://servidor:[OCULTO]@b",
            "https://ana@a.exemplo:abc@servidor/x # https://ana@a.exemplo:[OCULTO]@servidor/x",
            "{\"u\":\"https:\\/\\/ana:abc@servidor\"} # {\"u\":\"https:\\/\\/ana:[OCULTO]@servidor\"}"})
    void senhaDeEnderecoVaiAteAUltimaArroba(String cru, String esperado) {
        assertThat(esconde(cru)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[\n  \"abc\",\n  \"def\"\n]", "[\"a]b\", \"def\"]", "['a]b', ['def'], 'ghi']", "[{\"nome\": \"x\"}, \"def\"]",
            "[abc, def]", "(\"a b\" \"def\")", "(abc def)", "{\"a b\", \"def\"}"})
    void listaDeSegredosSomeComOTextoInteiroESemItensNaoMuda(String lista) {
        assertThat(esconde("{\"tokens\": " + lista + ", \"nome\": \"ana\"}")).isEqualTo(O);
        assertThat(esconde("{\"tokens\": [], \"nome\": \"ana\"}")).isEqualTo("{\"tokens\": [], \"nome\": \"ana\"}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"[123, \"V\"]", "[true, \"V\"]", "[null, \"V\"]", "[1,2,\"V\"]", "[a, \"V\"]"})
    void listaQueComecaSemAspasSomeComOTextoInteiro(String lista) {
        assertThat(esconde("{\"tokens\": " + lista.replace("V", "Inventado77xyz") + ", \"nome\": \"ana\"}")).isEqualTo(O);
    }

    @Test
    void listaCompridaSomeComOTextoInteiro() {
        for (String comeco : new String[] {"1, ".repeat(400), "\"abc\", ".repeat(20_000)}) {
            assertThat(esconde("tokens: [" + comeco + "\"Inventado77xyz\"]\nls")).isEqualTo(O);
        }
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
            "curl -d \"usa curl\" -d \"; docker \" -u ana:V x # curl -d \"usa curl\" -d \"; docker \" -u ana:O x",
            "curl -d docker -u ana:V x # curl -d docker -u ana:O x",
            "C:/bin\\curl.exe -u ana:V x # C:/bin\\curl.exe -u ana:O x",
            "curl x; sudo docker run -u 1000:1000 b # curl x; sudo docker run -u 1000:1000 b"})
    void escondeAteAFronteiraCerta(String cru, String esperado) {
        String texto = cru.replace("⏎", "\n").replace("V", "abc").replace("W", "def");
        assertThat(esconde(texto)).isEqualTo(esperado.replace("⏎", "\n").replaceAll("\\bO\\b", O));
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
