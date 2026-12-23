CREATE TABLE projeto (
    id    INTEGER PRIMARY KEY,
    chave TEXT NOT NULL CONSTRAINT projeto_chave_unica UNIQUE,
    pasta TEXT NOT NULL
) STRICT;

-- Pasta vazia é "pasta desconhecida": o projeto das sessões em que nenhum cwd apareceu.
INSERT INTO projeto (chave, pasta) VALUES ('desconhecida', '');

-- inicio e de_subagente dizem de que linha veio o projeto. Sem cwd, inicio fica nulo.
CREATE TABLE sessao (
    id           INTEGER PRIMARY KEY,
    codigo       TEXT NOT NULL CONSTRAINT sessao_codigo_unico UNIQUE,
    projeto      INTEGER NOT NULL REFERENCES projeto (id),
    inicio       INTEGER,
    de_subagente INTEGER NOT NULL
) STRICT;

CREATE TABLE acao (
    id       INTEGER PRIMARY KEY,
    codigo   TEXT NOT NULL CONSTRAINT acao_codigo_unico UNIQUE,
    sessao   INTEGER NOT NULL REFERENCES sessao (id),
    instante INTEGER NOT NULL,
    -- O comando, o caminho, o site ou o nome da ferramenta, já sem segredo.
    detalhe  TEXT NOT NULL
) STRICT;

CREATE INDEX acao_por_sessao ON acao (sessao, instante);

CREATE TABLE arquivo_lido (
    chave          TEXT PRIMARY KEY,
    posicao        INTEGER NOT NULL,
    linhas         INTEGER NOT NULL,
    inicio_tamanho INTEGER NOT NULL,
    inicio_resumo  TEXT NOT NULL
) STRICT;

PRAGMA user_version = 1;
