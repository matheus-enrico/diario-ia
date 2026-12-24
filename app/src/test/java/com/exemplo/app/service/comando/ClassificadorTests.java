package com.exemplo.app.service.comando;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.exemplo.app.model.Classificacao;
import com.exemplo.app.model.TextoCru;
import com.exemplo.app.model.TextoMontado;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** A tabela de comandos da seção 4.2 do SPEC, e o que há em volta de um comando. Aqui, "⏎" é uma quebra de linha. */
class ClassificadorTests {

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
            "apagou   # rm -rf build; rmdir a; unlink a; git rm a.txt; git clean -fd; find . -name x -delete; git -C app rm a; /bin/rm a; \\rm a",
            "testou   # mvn test; ./mvnw -q verify; mvn clean test; mvn -pl app verify; gradle test; ./gradlew :app:check; ./gradlew clean test",
            "testou   # npm test; pnpm test; yarn test; npm run test; pnpm run test; yarn run test; npm --prefix app test; pnpm --filter web test",
            "testou   # pytest; pytest -q tests; python -m pytest; python3 -m pytest -x; go test ./...; cargo test; dotnet test; npx jest; npx vitest run",
            "testou   # mvn test package; mvn verify install; gradle build test; gradle check assemble",
            "compilou # mvn compile; mvn -B package; ./mvnw clean install; gradle build; ./gradlew assemble; npm run build; pnpm run build; yarn run build",
            "compilou # javac A.java; go build ./...; cargo build --release; dotnet build; make; make test; mvn package -DskipTests; gradle build -x test",
            "instalou # brew install jq; apt install jq; apt-get install -y jq; apt-get -y install jq; npm install; npm i zod; npm add zod; pnpm install",
            "instalou # pnpm i; pnpm add zod; yarn add zod; pip install x; pip3 install x; python -m pip install x; python3 -m pip install x; uv add x",
            "instalou # uv pip install x; cargo add serde; cargo install x; go get x; go install x; gem install x",
            "outro    # ls; git status; mvn dependency:tree; mvn -pl test clean; gradle tasks; npm start; npm run lint; npm run test:unit; yarn; yarn install",
            "outro    # npm ci; python app.py; python -c test; go run .; cargo run; dotnet run; npx prettier; brew list; apt update; pip list; uv sync",
            "outro    # find . -name rm; git log --grep rm; git commit -m rm; command -v make; which rm; cat rm; docker exec a mvn test; gem list; xargs rm"})
    void cadaComandoDaTabelaTemOSeuTipo(String tipo, String comandos) {
        for (String comando : comandos.split("; ")) {
            assertThat(tipos(comando)).as(comando).isEqualTo(tipo);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '@', value = {
            "cd x && mvn test                          @ testou",
            "ls; cat a | grep b                        @ outro",
            "rm -rf a && npm install && npm run build  @ apagou instalou compilou",
            "npm test || rm -rf a                      @ testou apagou",
            "cat a | pytest; make                      @ testou compilou",
            "mvn test⏎git rm a                         @ testou apagou",
            "npm run build&&npm test|tail;rm a         @ testou apagou compilou",
            "make & rm a                               @ apagou compilou",
            "(cd app && mvn test) | tail               @ testou",
            "if mvn test; then rm a; fi                @ testou apagou",
            "for a in *; do rm $a; done                @ apagou",
            "{ rm a; make; }                           @ apagou compilou",
            "mvn \\⏎  -q \\⏎  test                       @ testou",
            "ls # rm a⏎make                            @ compilou",
            "ls && # don't⏎make                        @ compilou",
            "mvn test ; mvn install                    @ testou compilou"})
    void variosComandosDaoTodosOsTipos(String comando, String esperado) {
        assertThat(tipos(comando)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"sudo rm a", "sudo -u ana rm a", "env X=1 rm a", "env -u Y X=1 rm a", "time rm a", "X=1 rm a", "X=1 Y='a b' rm a",
            "sudo env X=1 time rm a", "X=$(date) rm a", "timeout 60 rm a", "timeout -k 5 60 rm a", "nohup rm a", "nice -n 5 rm a", "> x rm a"})
    void oQueVemAntesDoComandoEIgnorado(String comando) {
        assertThat(tipos(comando)).isEqualTo("apagou");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mvn test 2>&1", "mvn 2>&1 test", "mvn test &> a", "mvn test &>> a", "mvn test > a 2>&1", "mvn test >& a", "mvn test >| a",
            "mvn test 2>/dev/null", "mvn test < a", "mvn test <<< rm", "mvn > package test"})
    void redirecionarNaoSeparaComandosNemEscondeOResultado(String comando) {
        assertThat(tipos(comando)).isEqualTo("testou");
        assertThat(classifica(comando).saidaEscondida()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"echo \"rm -rf x\"", "echo 'a; rm -rf x'", "echo \"a && rm x\"", "echo 'a⏎rm x'", "git commit -m \"a⏎rm x\"",
            "echo \"a \\\" ; rm x\"", "echo $'a\\'; rm x'", "echo `rm x`", "echo $(rm x; make)", "echo \"$(echo \"a\"; rm x)\"", "\"rm\" x",
            "cat <<EOF⏎rm x⏎EOF", "cat > a.sh <<'EOF'⏎it's⏎rm x⏎EOF", "cat <<-\"F M\"⏎rm x⏎\tF M", "cat <<EOF⏎rm x", "cat <<A <<B⏎rm x⏎A⏎make⏎B",
            "git commit -m \"$(cat <<'EOF'⏎Usa \"make⏎rm -rf velho⏎don't; rm x⏎EOF⏎)\"", "bash -c 'rm x'", "ssh a \"rm x\"", "echo a\\;rm x",
            "echo $((1 << 2))⏎ls", "a=(rm x)", "diff <(rm x) a", "echo ${X} \"; rm x\"", "python3 - <<'PY'⏎import os⏎rm = 1⏎rm x⏎PY⏎ls"})
    void textoEntreAspasNuncaViraComando(String comando) {
        assertThat(tipos(comando)).isEqualTo("outro");
    }

    @Test
    void oComandoDepoisDoHeredocEDasAspasConta() {
        assertThat(tipos("cat > a <<'EOF'⏎rm x⏎EOF⏎mvn test")).isEqualTo("testou");
        assertThat(tipos("cat <<EOF | make⏎rm x⏎EOF")).isEqualTo("compilou");
        assertThat(tipos("git commit -m \"$(cat <<'EOF'⏎a \" b⏎EOF⏎)\" && mvn test")).isEqualTo("testou");
        assertThat(tipos("echo \"a $(echo ')') b\"; make")).isEqualTo("compilou");
    }

    @Test
    void textoSorteadoEntreAspasOuEmHeredocNaoMudaNada() {
        Random acaso = new Random(7);
        List<String> pedacos = List.of("rm -rf x", "mvn test", "\n", "; ", " && ", " | ", "$(", ")", "\"", "`", "# ", "<<EOF", "curl https://a.io ", "\\");
        for (int i = 0; i < 20_000; i++) {
            String texto = acaso.ints(1 + acaso.nextInt(8), 0, pedacos.size()).mapToObj(pedacos::get).collect(Collectors.joining());
            String comando = "echo '" + texto + "' && cat <<'FIM' > a\n" + texto + "\nFIM\nls";
            assertThat(tipos(comando)).as(comando).isEqualTo("outro");
        }
    }

    @Test
    void classificadorNuncaLancaErro() {
        Random acaso = new Random(11);
        List<String> pedacos = List.of("rm", "mvn", "test", "curl", "https://a.io", "http://[::1", "python", "-m", "sudo", "-u", "env", "timeout", "X=",
                " ", " ", " ", "\n", "\r", "\t", "\\", "'", "\"", "`", "$", "(", ")", "((", "$(", "<", ">", "<<", "<<-", "<<<EOF", "EOF", "\nEOF\n",
                "&", "&&", "|", ";", "#", "{", "}", "1", "😀", "\uD83D", "\u0000", "é", "/", "=", "-", "+", ":", "@", "*");
        for (int i = 0; i < 200_000; i++) {
            String comando = acaso.ints(acaso.nextInt(14), 0, pedacos.size()).mapToObj(pedacos::get).collect(Collectors.joining());
            Classificacao classificacao = classifica(comando);
            assertThat(classificacao.tipos().isEmpty() && classificacao.sites().isEmpty()).as(comando).isFalse();
            assertThat(classificacao.sites()).as(comando)
                    .allSatisfy(site -> assertThat(comando.substring(site.inicio(), site.fim())).startsWith("a.io"));
        }
    }

    /** Um texto feito para travar é lido de uma vez só. */
    @ParameterizedTest
    @ValueSource(strings = {"(", "((", "$(", "\"$(", "'", "\"", "`", "<<a ", "<<a\n", "a\n", ";", "\\", "#", "sudo ", "X=1 ", "curl https://a@", "1>", "$(<<a\n"})
    void textoRepetidoNaoTrava(String pedaco) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> classifica(pedaco.repeat(300_000)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
            "curl https://Spring.io/projects?a=1            # Spring.io",
            "curl -s 'https://a.io/x?y=1&z=2' | jq .        # a.io",
            "wget \"http://a.io:8080\"                      # a.io",
            "curl https://a.io?x=1&y=2                      # a.io",
            "curl -u ana:x https://ana:y@a.exemplo/z        # a.exemplo",
            "curl https://a.io http://b.io                  # a.io b.io",
            "curl --url=https://a.io                        # a.io",
            "curl --url https://a.io                        # a.io",
            "curl -H 'Referer: x' -e https://b.io https://a.io # a.io",
            "curl --proxy http://b.io -d https://c.io https://a.io # a.io",
            "curl http://10.0.0.5/x                         # 10.0.0.5",
            "curl http://[2001:db8::1]:80/x                 # [2001:db8::1]",
            "curl http://localhost.exemplo.com              # localhost.exemplo.com",
            "curl http://localhost:8080/x                   #",
            "curl http://LOCALHOST                          #",
            "curl http://app.localhost./x                   #",
            "wget http://127.0.0.1:8080                     #",
            "curl http://127.0.1.1                          #",
            "curl 'http://[::1]:8080/x'                     #",
            "curl http://0.0.0.0:80                         #",
            "curl a.io                                      #",
            "curl ftp://a.io                                #",
            "curl \"https://$SERVIDOR/x\"                   #",
            "curl https://$SERVIDOR                         #",
            "curl \"$URL\"                                  #",
            "echo https://a.io                              #",
            "echo curl https://a.io                         #"})
    void soContaSiteDeForaEGuardaSoONomeDoServidor(String comando, String sites) {
        Classificacao classificacao = classifica(comando);

        assertThat(classificacao.sites().stream().map(site -> comando.substring(site.inicio(), site.fim())).collect(Collectors.joining(" ")))
                .isEqualTo(sites == null ? "" : sites);
        assertThat(tipos(comando)).isEqualTo(sites == null ? "outro" : "");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mvn test | tail", "mvn test; ls", "mvn test || true", "mvn test⏎ls", "mvn test 2>&1 | tail -5", "(cd a && mvn test) | tail",
            "mvn test & ls", "mvn test |& tee a", "mvn test && ls | tail", "npm test; mvn test", "mvn test | ", "cd a && mvn test ; echo $?"})
    void oQueVemDepoisDosTestesPodeEsconderOResultado(String comando) {
        assertThat(classifica(comando).saidaEscondida()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"mvn test", "mvn test && ls", "mvn test && ls && rm a", "cd a; mvn test", "ls | grep a⏎mvn test", "ls || mvn test", "mvn test;",
            "mvn test⏎", "mvn test # a | b", "mvn test⏎⏎# fim⏎", "(cd a && mvn test)", "echo a | pytest", "ls | tail", "mvn test -Dx='a|b;c'"})
    void testeNoFimOuSeguidoSoDeEComercialNaoEscondeOResultado(String comando) {
        assertThat(classifica(comando).saidaEscondida()).isFalse();
    }

    private static Classificacao classifica(String comando) {
        return Classificador.classifica(new TextoMontado.Fontes(new TextoCru(comando.replace('⏎', '\n')),
                new TextoCru("/home/ana/loja-api"), new TextoCru("/casa")));
    }

    private static String tipos(String comando) {
        return Stream.of(classifica(comando)).flatMap(achado -> achado.tipos().stream()).map(tipo -> tipo.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining(" "));
    }
}
