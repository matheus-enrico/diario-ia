package com.exemplo.app.service.comando;

import java.util.List;

/** Um dos comandos de um texto do terminal, sem os redirecionamentos. */
record Comando(List<Palavra> palavras) {
}
