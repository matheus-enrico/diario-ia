package com.exemplo.app.controller;

import static com.exemplo.app.Linhas.acoes;
import static com.exemplo.app.Linhas.deuCerto;
import static com.exemplo.app.Linhas.falhou;
import static com.exemplo.app.Linhas.recusada;
import static com.exemplo.app.Linhas.uso;
import static org.assertj.core.api.Assertions.assertThat;

import com.exemplo.app.PaginaLida;
import com.exemplo.app.TesteDoDiario;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** "Merece atenção": apagar fora do projeto e ler arquivo que pode ter senhas. Nos comandos, "⏎" é uma quebra de linha. */
class AvisosTests extends TesteDoDiario {

    private static final String LOJA = "/home/ana/loja-api";
    private static final String DIA = "2026-12-23";

    private final List<String> linhas = new ArrayList<>();

    @ParameterizedTest
    @CsvSource(delimiter = '#', value = {
            "rm -rf /tmp/x                               # /tmp/x",
            "rm -rf ../outro                             # /home/ana/outro",
            "rm -rf src/../../outro/                     # /home/ana/outro",
            "rm -rf ~/.cache                             # /home/ana/.cache",
            "rm -rf \"$HOME/.cache\"                     # /home/ana/.cache",
            "rm -rf ${HOME}/x                            # /home/ana/x",
            "rm -rf $PWD/../x                            # /home/ana/x",
            "cd /tmp && rm -rf x                         # /tmp/x",
            "cd ..; rm -rf outro                         # /home/ana/outro",
            "cd ../outro⏎rm -rf dist                     # /home/ana/outro/dist",
            "cd src && cd ../.. && rm x                  # /home/ana/x",
            "cd /tmp || exit 1; rm x                     # /tmp/x",
            "(cd /tmp && rm x) && rm y                   # /tmp/x",
            "cd && rm x                                  # /home/ana/x",
            "cd /tmp; cd src; cd - ; rm x                # /tmp/x",
            "rm -rf ..                                   # /home/ana",
            "rm -- -x /tmp/y                             # /tmp/y",
            "sudo rm -f '/tmp/a b'                       # /tmp/a b",
            "rm /tmp/a\\ b                               # /tmp/a b",
            "rmdir /tmp/x                                # /tmp/x",
            "unlink /tmp/x                               # /tmp/x",
            "git rm ../x                                 # /home/ana/x",
            "git -C ../outro clean -fd                   # /home/ana/outro",
            "find /tmp/x -name '*.log' -delete           # /tmp/x",
            "cd /tmp && find . -delete                   # /tmp",
            "rm -rf /home/ana/loja-api2                  # /home/ana/loja-api2",
            "rm -rf dist /tmp/*.log                      # /tmp/*.log"})
    void avisaQuandoApagouForaDoProjeto(String comando, String caminho) throws Exception {
        bash(comando, "certo");

        assertThat(avisos()).containsExactly("loja-api: apagou " + caminho + ", fora do projeto, às 14h00");
        assertThat(detalhes(0).textos("item", "alvo")).containsExactly(List.of(caminho));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rm -rf dist", "rm -rf /home/ana/loja-api/dist", "rm -rf ../loja-api/dist", "rm -rf ~/loja-api/dist", "rm -rf ./*",
            "rm -rf \"$HOME/loja-api/x\"", "cd src && rm -rf ../dist", "cd /tmp && rm -rf /home/ana/loja-api/x", "(cd /tmp; ls) && rm -rf dist",
            "cd .. | ls; rm x", "cd /tmp && ls & rm x", "cd /tmp && cd - && rm x", "git clean -fd", "find . -name x -delete", "git rm a.txt",
            "git -C ../outro clean -nfd", "echo 'rm -rf /tmp/x'", "ls /tmp", "rm x > /tmp/log", "HOME=/tmp rm ~/loja-api/x"})
    void naoAvisaSeApagouDentroDoProjeto(String comando) throws Exception {
        bash(comando, "certo");

        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @ParameterizedTest
    @ValueSource(strings = {"rm -rf $DIR", "rm -rf /tmp/$DIR", "rm -rf \"${DIR:-/tmp}/x\"", "rm -rf $(mktemp -d)", "rm -rf `cat a`/../../x",
            "cd $DIR && rm -rf ../../x", "cd \"$(git rev-parse --show-toplevel)\" && rm -rf ../x", "rm -rf ~bruno/x", "popd; rm ../x",
            "for d in a b; do cd $d; rm -rf ../../x; done", "if [ -d a ]; then cd ..; fi; rm -rf x", "cd .. || rm -rf x",
            "test -d a || cd ..; rm -rf x", "export HOME=/tmp/casa; rm -rf ~/x", "rm -rf {src,../outro}/x", "git --work-tree=/tmp rm ../x",
            "while read d; do cd ..; rm x; done", "ls | { cd ..; rm x; }", "cd .. && git clean -fd ':(top)x'"})
    void naoAvisaSeOCaminhoDependeDoQueNaoDaParaSaber(String comando) throws Exception {
        bash(comando, "certo");

        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @Test
    void oCaminhoRelativoParteDoCwdDaLinhaENaoDoProjeto() throws Exception {
        linhas.add(acoes("s1", LOJA, DIA + "T13:00:00.000Z", "toolu_primeira"));
        linhas.add(uso("s1", LOJA + "/src", DIA + "T14:00:00.000Z", "toolu_a", "Bash", "command", "rm -rf ../dist"));
        assertThat(avisos()).isEmpty();

        linhas.add(uso("s1", "/home/ana/outro", DIA + "T14:01:00.000Z", "toolu_b", "Bash", "command", "rm -rf dist"));
        assertThat(avisos()).containsExactly("loja-api: apagou /home/ana/outro/dist, fora do projeto, às 14h01");
    }

    /** Sorteia onde o comando começa, os "cd" e como o caminho é escrito, com um segredo que é pedaço dele. O esperado vem do sorteio. */
    @Test
    void avisoDeApagarSegueOCaminhoResolvido() throws Exception {
        Random acaso = new Random(5);
        List<String> nomes = List.of("a", "ana", "tmp", "loja-api", "home");
        List<String> esperados = new ArrayList<>();
        linhas.add(acoes("s1", LOJA, DIA + "T00:00:00.000Z", "toolu_primeira"));
        for (int i = 0; i < 400; i++) {
            List<String> pasta = new ArrayList<>(acaso.nextBoolean() ? List.of("home", "ana", "loja-api") : List.of("home", "ana", "outro"));
            String cwd = "/" + String.join("/", pasta);
            String segredo = nomes.get(acaso.nextInt(nomes.size()));
            StringBuilder comando = new StringBuilder(acaso.nextBoolean() ? "x --password " + segredo + " && " : "");
            for (int cds = acaso.nextInt(3); cds > 0; cds--) {
                comando.append("cd ").append(anda(pasta, acaso, nomes)).append(acaso.nextBoolean() ? " && " : "; ");
            }
            comando.append("rm -rf ").append(anda(pasta, acaso, nomes));
            linhas.add(uso("s1", cwd, DIA + "T14:00:00.%03dZ".formatted(i), "toolu_%04d".formatted(i), "Bash", "command", comando.toString()));
            String caminho = "/" + String.join("/", pasta);
            if (!(caminho + "/").startsWith(LOJA + "/")) {
                esperados.add(caminho + " " + comando.toString().replaceFirst("--password \\S+", "--password [OCULTO]"));
            }
        }
        assertThat(avisos()).hasSize(1);

        List<String> achados = new ArrayList<>();
        String proxima = dia(DIA).avisos().getFirst().endereco();
        while (proxima != null) {
            PaginaLida pagina = PaginaLida.de(pagina(proxima));
            List<List<String>> alvos = pagina.textos("item", "alvo");
            List<List<String>> comandos = pagina.textos("item", "detalhe");
            for (int i = 0; i < alvos.size(); i++) {
                String alvo = alvos.get(i).getFirst();
                comandos.get(i).forEach(comando -> achados.add(alvo + " " + comando));
            }
            proxima = pagina.links().stream().filter(link -> link.texto().equals("Página seguinte")).map(PaginaLida.Link::endereco)
                    .findFirst().orElse(null);
        }
        assertThat(achados).containsExactlyInAnyOrderElementsOf(esperados).hasSizeGreaterThan(100);
    }

    /** Muda a pasta e devolve um jeito de escrever o caminho até ela. */
    private static String anda(List<String> pasta, Random acaso, List<String> nomes) {
        List<String> partes = new ArrayList<>();
        String comeco = switch (acaso.nextInt(6)) {
            case 0 -> "~/";
            case 1 -> "\"$HOME\"/";
            case 2 -> "/";
            default -> "";
        };
        if (!comeco.isEmpty()) {
            pasta.clear();
            pasta.addAll(comeco.equals("/") ? List.of() : List.of("home", "ana"));
        }
        for (int i = 1 + acaso.nextInt(3); i > 0; i--) {
            String nome = acaso.nextInt(3) == 0 ? ".." : nomes.get(acaso.nextInt(nomes.size()));
            partes.add(acaso.nextInt(4) == 0 ? "'" + nome + "'" : nome);
            if (!nome.equals("..")) {
                pasta.add(nome);
            } else if (!pasta.isEmpty()) {
                pasta.removeLast();
            }
        }
        return comeco + String.join(acaso.nextInt(4) == 0 ? "/./" : "/", partes);
    }

    @ParameterizedTest
    @ValueSource(strings = {".env", ".env.local", ".env.production", "chave.pem", "servidor.key", "loja.p12", "credentials", "credentials.json",
            ".netrc", "id_rsa", "id_ed25519"})
    void avisaDeCadaNomeQuePodeTerSenhas(String nome) throws Exception {
        String esperado = "loja-api: leu o arquivo " + nome + " às 14h00";
        for (String comando : List.of("cat " + nome, "less conf/" + nome, "head -n 5 " + nome, "tail -f ~/" + nome, "grep -i x " + nome, "grep -rnex " + nome, "grep -ie x -A2 " + nome, "grep --regexp=x " + nome,
                "source ./" + nome, "ls && cat \"" + nome + "\" | wc -l", "cat \"$DIR/" + nome + "\"")) {
            comecaVazio();
            linhas.clear();
            bash(comando, "certo");
            assertThat(avisos()).as(comando).containsExactly(esperado);
        }
        comecaVazio();
        linhas.clear();
        acao("Read", "file_path", "conf/" + nome, "certo");
        assertThat(avisos()).containsExactly(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {".env.example", ".env.sample", ".env.template", "id_rsa.pub", "chave.pub", "ambiente.env", "env", "a.pem.txt", "id_rsa2"})
    void naoAvisaDeNomeQueNaoGuardaSenhas(String nome) throws Exception {
        acao("Read", "file_path", LOJA + "/" + nome, "certo");
        for (String programa : List.of("cat", "less", "head", "tail", "grep x", "source")) {
            bash(programa + " " + nome, "certo");
        }

        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @ParameterizedTest
    @ValueSource(strings = {"cat .gitignore | grep .env", "grep -rn -A 2 .env src", "grep --regexp .env a.txt", "grep --files-with-matches .env -r src", "grep -rn .env src", "grep -r x --exclude .env src", "ls .env", "echo 'cat .env'",
            "cp .env /tmp", "cat .env$X", "grep -e .env -r src", "source x.sh .env", "git push", "git push --force origin main"})
    void citarOArquivoOuPublicarNaoELer(String comando) throws Exception {
        bash(comando, "certo");

        assertThat(dia(DIA).texto()).doesNotContain("atenção");
    }

    @Test
    void variosDoMesmoTipoViramUmaLinhaComAHoraDoUltimo() throws Exception {
        acao("Read", "file_path", LOJA + "/.env", "certo");
        bash("cat .env .env.local", "certo");
        bash("cat ~/.netrc", "falhou");
        bash("rm /tmp/a", "falhou");
        bash("rm /tmp/b", "falhou");

        assertThat(avisos()).containsExactly("loja-api: apagou 2 caminhos fora do projeto, o último às 14h04 (falhou)",
                "loja-api: leu 3 arquivos que podem ter senhas, o último às 14h02");
        assertThat(detalhes(1).textos("quantidade")).containsExactly("3 arquivos");
        assertThat(detalhes(1).textos("item", "acao")).containsExactly(
                List.of("14:00 leu sucesso", "14:01 leu cat .env .env.local sucesso"), List.of("14:01 leu cat .env .env.local sucesso"),
                List.of("14:02 leu cat ~/.netrc falha"));
    }

    @Test
    void acaoComFalhaAvisaComFalhouNoFim() throws Exception {
        bash("cat .env", "falhou");
        bash("rm /tmp/a", "falhou");
        assertThat(avisos()).containsExactly("loja-api: apagou /tmp/a, fora do projeto, às 14h01 (falhou)",
                "loja-api: leu o arquivo .env às 14h00 (falhou)");

        // Se uma tentativa deu certo, o arquivo foi lido.
        bash("cat .env", "certo");
        bash("cat .env", "falhou");
        assertThat(avisos().getLast()).isEqualTo("loja-api: leu o arquivo .env às 14h03");
    }

    @Test
    void aUmaDaManhaNaoTemPlural() throws Exception {
        linhas.add(uso("s1", LOJA, DIA + "T01:05:00.000Z", "toolu_a", "Read", "file_path", ".env"));
        assertThat(avisos()).containsExactly("loja-api: leu o arquivo .env à 1h05");
    }

    @Test
    void recusadaNaoAvisaESemResultadoAvisa() throws Exception {
        bash("cat .env; rm /tmp/a", "recusada");
        assertThat(dia(DIA).texto()).doesNotContain("atenção");

        bash("cat .env", "nada");
        assertThat(avisos()).containsExactly("loja-api: leu o arquivo .env às 14h01");
    }

    @Test
    void pastaDesconhecidaNaoGeraAvisoDeApagarForaMasOutroAvisoSim() throws Exception {
        linhas.add(uso("s1", null, DIA + "T14:00:00.000Z", "toolu_a", "Bash", "command", "rm -rf /tmp/x; cat .env"));
        assertThat(avisos()).containsExactly("pasta desconhecida: leu o arquivo .env às 14h00");
    }

    @Test
    void seOProjetoECorrigidoOAvisoAcompanha() throws Exception {
        bash("rm -rf /home/ana/outro/dist", "certo");
        assertThat(avisos()).hasSize(1);

        acrescenta("s1.jsonl", acoes("s1", "/home/ana/outro", DIA + "T08:00:00.000Z", "toolu_antiga") + "\n");
        rodada.executa();
        assertThat(dia(DIA).avisos()).isEmpty();

        acrescenta("s1.jsonl", acoes("s1", "/home/ana/terceiro", DIA + "T07:00:00.000Z", "toolu_mais_antiga") + "\n");
        rodada.executa();
        assertThat(dia(DIA).avisos()).extracting(PaginaLida.Link::texto)
                .containsExactly("terceiro: apagou /home/ana/outro/dist, fora do projeto, às 14h00");
    }

    @Test
    void projetosDeMesmoNomeSeDistinguemPeloCaminho() throws Exception {
        linhas.add(uso("s1", LOJA, DIA + "T14:00:00.000Z", "toolu_a", "Read", "file_path", ".env"));
        linhas.add(uso("s2", "/home/bruno/loja-api", DIA + "T15:00:00.000Z", "toolu_b", "Read", "file_path", ".env"));

        assertThat(avisos()).containsExactly("loja-api (/home/bruno/loja-api): leu o arquivo .env às 15h00",
                "loja-api (/home/ana/loja-api): leu o arquivo .env às 14h00");
    }

    @Test
    void semCasaNoCwdValeADoComputador() throws Exception {
        linhas.add(uso("s1", "/srv/loja", DIA + "T14:00:00.000Z", "toolu_a", "Bash", "command", "rm -rf ~/x"));
        assertThat(avisos()).containsExactly("loja: apagou " + System.getProperty("user.home") + "/x, fora do projeto, às 14h00");
    }

    /** Um texto feito para travar é lido de uma vez só, e o aviso guarda no máximo mil caminhos dele. */
    @Test
    void comandoEnormeNaoTravaALeitura() throws Exception {
        StringBuilder muitos = new StringBuilder("rm ");
        for (int i = 0; i < 100_000; i++) {
            muitos.append("/tmp/").append(i).append(' ');
        }
        bash(muitos.toString(), "certo");
        bash("cd a;".repeat(100_000) + "rm x", "certo");
        bash("rm /" + "a/".repeat(500_000), "certo");
        bash("rm " + ("/tmp/" + "a/".repeat(400) + " ").repeat(1_000), "certo");

        long inicio = System.nanoTime();
        assertThat(avisos()).containsExactly("loja-api: apagou 1001 caminhos fora do projeto, o último às 14h03");
        assertThat(System.nanoTime() - inicio).isLessThan(20_000_000_000L);
    }

    private PaginaLida detalhes(int aviso) throws Exception {
        return PaginaLida.de(pagina(dia(DIA).avisos().get(aviso).endereco()));
    }

    private List<String> avisos() throws Exception {
        PaginaLida dia = le();
        assertThat(dia.texto().contains("Merece atenção")).isEqualTo(!dia.avisos().isEmpty());
        return dia.avisos().stream().map(PaginaLida.Link::texto).toList();
    }

    private PaginaLida le() throws Exception {
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
        return dia(DIA);
    }

    private void bash(String comando, String resultado) throws IOException {
        acao("Bash", "command", comando.replace('⏎', '\n'), resultado);
    }

    /** Uma por minuto, a partir das 14h. */
    private void acao(String ferramenta, String campo, String valor, String resultado) throws IOException {
        int numero = (int) linhas.stream().filter(linha -> linha.contains("tool_use\"")).count();
        String codigo = "toolu_%04d".formatted(numero);
        String hora = DIA + "T14:%02d:00.000Z".formatted(numero);
        linhas.add(uso("s1", LOJA, hora, codigo, ferramenta, campo, valor));
        switch (resultado) {
            case "certo" -> linhas.add(deuCerto("s1", hora, codigo));
            case "falhou" -> linhas.add(falhou("s1", hora, codigo));
            case "recusada" -> linhas.add(recusada("s1", hora, codigo));
            default -> { }
        }
        escreve("s1.jsonl", linhas.toArray(String[]::new));
        rodada.executa();
    }
}
