#!/usr/bin/env bash
# Barra dado pessoal antes de ele ir para o GitHub: e-mail, telefone, CPF e pasta de usuário do computador.
# Lê um texto pela entrada e mostra as linhas com problema. Quem chama, na microVM: todo git push e todo gh.
# Uso: scripts/privado.sh < texto        USUARIO=<nome> barra também esse nome, em qualquer lugar.
exec python3 -I -c '
import os, re, sys
nomes = {"ana", "bia", "bruno", "carla", "diego", "elisa", "agent", "runner", "user", "usuario", "voce", "exemplo", "fulano", "nome", "cliente"}
dominio = re.compile(r"(^|\.)(example|exemplo|noreply|test|invalid|local|localhost)(\.|$)|^(github\.com|users\.noreply\.github\.com|anthropic\.com)$", re.I)
usuario = os.environ.get("USUARIO", "")
ruim = False
def problema(l):
    for m in re.finditer(r"(?:[/\\]|(?<![A-Za-z])-)(?:Users|home)[/\\-]+([A-Za-z0-9._]+)", l):
        if m[1].lower().strip(".") not in nomes: return "pasta de usuário do computador"
    for m in re.finditer(r"[A-Za-z0-9._%+-]+@([A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,})\b", l):
        if not dominio.search(m[1]): return "e-mail"
    if usuario and re.search(r"(?<![A-Za-z0-9])" + re.escape(usuario) + r"(?![A-Za-z0-9])", l, re.I): return "nome de usuário do computador"
    if re.search(r"(?<!\d)\d{3}\.\d{3}\.\d{3}-\d{2}(?!\d)", l): return "CPF"
    if re.search(r"(?<![\d.])(\+\d{2,3}[ -]?\(?\d{2,3}\)?[ -]?\d{3,5}[ -]?\d{3,4}|\(\d{2}\) ?9?\d{4}-\d{4})(?!\d)", l): return "telefone"
for n, l in enumerate(sys.stdin.buffer.read().decode("utf-8", "replace").splitlines(), 1):
    p = problema(l)
    if p: print(f"linha {n}: {p}: {l.strip()[:160]}"); ruim = True
sys.exit(ruim)'
