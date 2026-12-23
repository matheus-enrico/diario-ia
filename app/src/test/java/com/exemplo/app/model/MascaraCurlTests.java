package com.exemplo.app.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O "-u" só é do curl até o comando dele acabar. No exemplo, V é o segredo e o ⏎, a quebra de linha. */
class MascaraCurlTests {

    private static final String O = "[OCULTO]";

    @ParameterizedTest
    @ValueSource(strings = {
            "curl x && date -u +%H:%M:%S", "curl x || date -u +%H:%M", "curl x; date -u +\"%Y-%m-%dT%H:%M:%SZ\"", "curl x | rsync -u a:b c",
            "curl x & rsync -u a:b c", "curl x⏎date -u +%H:%M", "curl x \\⏎  -H \"a: b\"⏎date -u +%H:%M", "curl \"x\\\\\" && date -u +%H:%M",
            "curl -d \"it's\" x && date -u +%H:%M", "curl x && mvn test -DbaseUrl=http://localhost:8080", "curl -s -DbaseU http://x:80",
            "curl x && docker-compose run -u 1000:1000 app", "curl x && timeout 60 docker run -u 1000:1000 app",
            "X=\"$(curl \"http://x\")\" && date -u +%H:%M", "X=$(curl x | jq .a); date -u +%H:%M", "echo $(curl x) $(date -u +%H:%M)",
            "echo \"$(curl x) $(date -u +%H:%M)\"", "if curl x; then date -u +%H:%M; fi", "sh -c 'curl x && date -u +%H:%M'",
            "S=$(curl -s -o /dev/null -w \"%{http_code}\" x); docker run --user \"$(id -u):$(id -g)\" node",
            "until curl -sf x; do sleep 1; done; docker exec -u ana" + ":dev app ls", "curl -s x && git push -u origin main:main",
            "echo \"it's ok\"; curl -d '{\"a\":\"b\"}' x⏎date -u '+%H:%M:%S'",
            "sh -c 'curl \"x\" && docker run -u 1000:1000 b'", "sh -c 'curl \"x\"⏎docker run -u 1000:1000 b'", "sh -c 'curl \"x\"' && date -u +%H:%M"})
    void opcaoDeOutroComandoNaoMuda(String comando) {
        assertThat(esconde(comando, "")).isEqualTo(comando.replace("⏎", "\n"));
    }

    /** O sinal que parece encerrar o comando está entre aspas, entre parênteses, escapado ou é parte de outra coisa. */
    @ParameterizedTest
    @ValueSource(strings = {
            "curl x 2>&1 -u ana:V", "curl x &> a.txt -u ana:V", "curl x >| a.txt -u ana:V", "curl http://x/?a=1&b=2 -u ana:V",
            "curl $(kubectl get svc | grep x) -u ana:V", "curl `echo a; echo b` -u ana:V x", "curl x \\; -u ana:V", "curl x \\⏎  -u ana:V",
            "curl x \\\r⏎  -u ana:V", "curl \\\r⏎  https://x -u ana:V", "curl x⏎  -u ana:V", "curl⏎  https://x⏎  -u ana:V", "curl -d '⏎a;⏎b⏎' -u ana:V x",
            "curl -d \"usa curl; x\" -u ana:V x", "curl a; date; curl -u ana:V x", "(curl a; date) && curl -u ana:V x",
            "curl a⏎date⏎curl -u ana:V x", "curl -ksSLu ana:V x", "curl -U ana:V x", "case $1 in a) curl x; curl -u ana:V x ;; esac",
            "docker run -u 1000:1000 curlimages/curl:8.1.0 -s -u ana:V x", "curl x <(echo a; echo b) -u ana:V",
            "curl -s x | grep -E \"(a|b)\" ; curl --user ana:V y", "# 1) testa⏎curl -s x -u ana:V", "curl -u ana:V -d @- x <<EOF⏎a; b⏎EOF",
            "curl -A \"Mozilla/5.0 (X11; Linux)\" -F 'f=@a;type=b' -u ana:V x"})
    void opcaoDoCurlEscondeSoASenha(String comando) {
        for (String segredo : new String[] {"zeca", "1000"}) {
            assertThat(esconde(comando, segredo)).as(segredo).isEqualTo(comando.replace("⏎", "\n").replace("V", O));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "curl -H \"$(f \"a; b\" c)\" -u ana:V x", "curl -d \"`echo a; echo b`\" -u ana:V x", "curl -d $'it\\'s; x' -u ana:V",
            "sh -c 'curl -d \"a=1&b=2; c\" -u 1234:V x'", "sh -c \"curl -d \\\"a; c\\\" -u ana:V x\"", "sh -c \"curl -H 'a; b' -u ana:V x\"",
            "[\"curl\",⏎ \"-s\",⏎ \"-u\",⏎ \"ana:V\"]", "- curl⏎- https://x⏎- -u⏎- 1000:V", "[curl,⏎ https://x,⏎ -u,⏎ ana:V]",
            "sh -c \"X=\\\"$(curl -d \\\"; docker \\\" -u ana:V)\\\" b\"", "d'água e curl -d '; docker ' -u ana:'V'\\''x'",
            "sh -c 'curl $(a | b) -u ana:V \"x\"'", "curl.exe x `⏎  -H \"a: b\" `⏎  -u \"ana:V\"",
            "curl -d \"$(cat <<'EOF'⏎{\"a\": \"it's; c\"}⏎EOF⏎)\" -u ana:V x", "# não funciona: d'oh⏎curl -s \"x\" -u ana:V"})
    void naDuvidaSeOComandoAcabouOTextoInteiroSome(String comando) {
        for (String segredo : new String[] {"zeca", "1000"}) {
            assertThat(esconde(comando, segredo)).as(segredo).isEqualTo(O);
        }
    }

    private static String esconde(String comando, String segredo) {
        return TextoSeguro.de(new TextoCru(comando.replace("⏎", "\n").replace("V", segredo))).valor();
    }
}
