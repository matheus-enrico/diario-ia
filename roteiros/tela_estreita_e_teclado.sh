#!/usr/bin/env bash
# Usa todas as páginas numa tela de 390 pixels, sem rolar para o lado, e só com o teclado, vendo onde o foco está.

curl -sf --noproxy '*' -m 5 -o /dev/null "$URL_APP/" || { echo "A página não respondeu."; exit 1; }

marca="t$(date +%s)$$"
# Tudo comprido e sem espaço: projeto, comando, caminho, pacote e palavra da conversa.
python3 -I - "$marca" > "$ENTRADA_APP/$marca.jsonl" <<'PY'
import json, sys
marca, longo = sys.argv[1], "x" * 400
pasta = f"/home/ana/{longo[:200]}/{marca}{longo[:200]}"
def linha(minuto, tipo, codigo, conteudo):
    print(json.dumps({"type": tipo, "uuid": f"{marca}-{codigo}", "sessionId": marca, "cwd": pasta, "timestamp": f"2026-11-05T12:{minuto:02}:00.000Z",
                      "isSidechain": False, "message": {"role": tipo, "content": conteudo}}))
acoes = [("Bash", {"command": f"echo {longo}{longo}"}), ("Bash", {"command": f"rm -rf /tmp/{longo[:240]}"}), ("Bash", {"command": f"npm install {longo[:200]}"}),
         ("Read", {"file_path": f"{pasta}/.env"}), ("Edit", {"file_path": f"{pasta}/{longo[:240]}.java", "old_string": "a", "new_string": "b"}),
         ("Bash", {"command": "mvn test"}), ("WebFetch", {"url": f"https://{'a' * 60}.{'b' * 60}.example/"})]
for n, (ferramenta, entrada) in enumerate(acoes):
    linha(n, "assistant", f"a{n}", [{"type": "tool_use", "id": f"{marca}-{n}", "name": ferramenta, "input": entrada}])
    linha(n, "user", f"r{n}", [{"type": "tool_result", "tool_use_id": f"{marca}-{n}", "is_error": n == 5, "content": "ok"}])
for n in range(25):
    linha(20 + n, "user", f"m{n}", f"{marca} {longo}")
PY

limite=$((SECONDS + 40))
until grep -qF '25 mensagens encontradas' <<< "$(curl -sf --noproxy '*' -m 5 "$URL_APP/busca?texto=$marca")"; do
  [ $SECONDS -lt $limite ] || { echo "Em 40 segundos os registros não apareceram."; exit 1; }
  sleep 1
done

export PLAYWRIGHT_CLI_SESSION=$marca
trap 'navegador close > /dev/null 2>&1 || true' EXIT
navegador open "$URL_APP/" > /dev/null
resultado=$(navegador --raw run-code "async page => {
  const raiz = '$URL_APP', problemas = [];
  await page.setViewportSize({ width: 390, height: 800 });
  const links = filtro => page.evaluate(f => [...document.links].map(a => a.href).filter(h => h.includes(f)), filtro);
  await page.goto(raiz + '/?dia=2026-11-05');
  const detalhes = await links('/detalhes');
  await page.goto(raiz + '/busca?texto=$marca');
  const conversa = (await links('/conversa'))[0];
  if (detalhes.length < 9 || !conversa) return 'Faltam páginas: ' + detalhes.length + ' detalhes, conversa ' + conversa;
  const paginas = ['/', '/?dia=2026-11-05', '/?dia=2020-01-01', '/?dia=ontem', '/busca', '/busca?texto=$marca', '/busca?texto=$marca&pagina=2',
    '/busca?texto=' + 'y'.repeat(201), '/busca?texto=a&de=ontem', '/nao-existe', '/detalhes?dia=2026-11-05&projeto=999999&linha=outros']
    .map(caminho => raiz + caminho).concat(detalhes, conversa);
  for (const endereco of paginas) {
    const pagina = endereco.slice(raiz.length, raiz.length + 60);
    await page.goto(endereco);
    await page.evaluate(() => document.querySelectorAll('details').forEach(d => { d.open = true; }));
    const largura = await page.evaluate(() => Math.max(document.documentElement.scrollWidth, document.body.scrollWidth,
      ...[...document.querySelectorAll('main *')].map(e => Math.ceil(e.getBoundingClientRect().right))));
    if (largura > 390) problemas.push(pagina + ': o conteúdo tem ' + largura + ' pixels de largura');
    // Do começo da página, e não da mensagem escolhida, para onde o endereço da conversa leva.
    await page.goto(endereco.split('#')[0]);
    const total = await page.evaluate(() => {
      // Fora da página do dia, o calendário não aparece em tela estreita.
      const todos = [...document.querySelectorAll('a, button, input, select, summary')].filter(e => e.getClientRects().length > 0);
      todos.forEach((e, i) => { e.dataset.ordem = i; });
      return todos.length;
    });
    const vistos = [];
    // Um campo de data tem várias paradas: dia, mês, ano e calendário.
    for (let toque = 0; toque < total + 15 && vistos.length < total; toque++) {
      await page.keyboard.press('Tab');
      const foco = await page.evaluate(() => {
        const e = document.activeElement, estilo = getComputedStyle(e), lugar = e.getBoundingClientRect();
        return { ordem: e.dataset.ordem, visivel: estilo.outlineStyle !== 'none' && parseFloat(estilo.outlineWidth) >= 2 && lugar.width > 0
          && lugar.bottom > 0 && lugar.top < innerHeight };
      });
      if (foco.ordem === undefined || vistos.at(-1) === +foco.ordem) continue;
      vistos.push(+foco.ordem);
      if (!foco.visivel) problemas.push(pagina + ': o foco não aparece no item ' + foco.ordem);
    }
    if (total === 0 || vistos.length !== total || vistos.some((ordem, i) => ordem !== i))
      problemas.push(pagina + ': o Tab passou por [' + vistos + '] de ' + total + ' itens');
  }
  // Uma tarefa inteira sem o mouse: do dia à busca, dela à conversa, e um comando comprido aberto.
  // Na página do dia, a busca é o terceiro item. Nela, o primeiro pula o calendário e leva ao conteúdo.
  await page.goto(raiz + '/');
  for (let toque = 0; toque < 3; toque++) await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await page.waitForURL('**/busca');
  await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await page.keyboard.press('Tab');
  await page.keyboard.press('Tab');
  await page.keyboard.type('$marca');
  await page.keyboard.press('Enter');
  await page.waitForURL('**/busca?texto=$marca*');
  await page.locator('.trecho').first().focus();
  await page.keyboard.press('Enter');
  await page.waitForURL('**/conversa?*');
  await page.goto(detalhes.find(endereco => endereco.includes('linha=outros')));
  await page.locator('summary').first().focus();
  await page.keyboard.press('Enter');
  if (!await page.evaluate(() => document.querySelector('details').open)) problemas.push('O comando comprido não abriu com o teclado');
  return problemas.length ? problemas.join(' | ') : 'certo, ' + paginas.length + ' páginas';
}")
grep -qE '^"?certo, ' <<< "$resultado" || { echo "$resultado"; exit 1; }
