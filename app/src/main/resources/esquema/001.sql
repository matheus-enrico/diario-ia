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
    detalhe  TEXT NOT NULL,
    -- 1 se o código de saída do comando não é o dos testes que ele rodou, como em "mvn test | tail".
    saida_escondida INTEGER NOT NULL
) STRICT;

CREATE INDEX acao_por_sessao ON acao (sessao, instante);
CREATE INDEX acao_por_instante ON acao (instante, sessao);

-- O que uma ação fez. A chave reconhece o arquivo ou o site; o alvo, já sem segredo, só serve para mostrar.
CREATE TABLE efeito (
    acao  INTEGER NOT NULL REFERENCES acao (id) ON DELETE CASCADE,
    tipo  TEXT NOT NULL CHECK (tipo IN ('escreveu', 'alterou', 'leu', 'testou', 'apagou', 'instalou', 'compilou',
                                           'acessou_site', 'outro')),
    chave TEXT NOT NULL,
    alvo  TEXT NOT NULL,
    PRIMARY KEY (acao, tipo, chave),
    -- Arquivo e site contam por chave; o resto conta por ação.
    CONSTRAINT efeito_unidade CHECK ((tipo IN ('escreveu', 'alterou', 'leu', 'acessou_site')) = (chave <> ''))
) STRICT, WITHOUT ROWID;

-- O que pode virar aviso. O alvo, já sem segredo, só serve para mostrar; quem reconhece é a chave.
CREATE TABLE suspeita (
    acao   INTEGER NOT NULL REFERENCES acao (id) ON DELETE CASCADE,
    aviso  TEXT NOT NULL CHECK (aviso IN ('apagou_fora', 'instalou', 'senhas')),
    chave  TEXT NOT NULL,
    alvo   TEXT NOT NULL,
    -- Num caminho apagado, as chaves dele e de cada pasta acima, separadas por espaço.
    pastas TEXT NOT NULL,
    -- 1 se só vale quando o resultado diz que o arquivo foi criado.
    so_se_criou INTEGER NOT NULL,
    PRIMARY KEY (acao, aviso, chave)
) STRICT, WITHOUT ROWID;

-- Guarda o código da ação, e não o id: o resultado pode ser lido antes dela.
CREATE TABLE resultado (
    acao     TEXT PRIMARY KEY,
    situacao TEXT NOT NULL CHECK (situacao IN ('sucesso', 'falha', 'desconhecido', 'nao_executada')),
    criou    INTEGER NOT NULL,
    -- O que disse o resumo de testes na saída, que não é guardada. Só vale se a ação tiver saida_escondida.
    testes   TEXT CHECK (testes IN ('sucesso', 'falha'))
) STRICT, WITHOUT ROWID;

-- O resumo e os detalhes leem daqui, com o mesmo filtro: por isso as quantidades batem.
CREATE VIEW linha_do_dia AS
SELECT sessao.projeto,
       acao.instante,
       acao.codigo,
       acao.detalhe,
       CASE WHEN efeito.tipo = 'testou' AND acao.saida_escondida = 1 AND resultado.situacao IS NOT 'nao_executada'
            THEN coalesce(resultado.testes, 'desconhecido')
            ELSE coalesce(resultado.situacao, 'desconhecido') END AS situacao,
       CASE WHEN efeito.tipo = 'testou' THEN 'testes'
            WHEN efeito.tipo IN ('apagou', 'instalou', 'compilou') THEN efeito.tipo
            WHEN efeito.tipo = 'acessou_site' THEN 'sites'
            WHEN efeito.tipo = 'outro' THEN 'outros'
            ELSE 'arquivos' END AS linha,
       CASE WHEN efeito.tipo <> 'escreveu' THEN efeito.tipo
            WHEN resultado.criou = 1 THEN 'criou'
            ELSE 'alterou' END AS tipo,
       CASE efeito.chave WHEN '' THEN acao.codigo ELSE efeito.chave END AS unidade,
       efeito.alvo,
       CASE WHEN resultado.situacao = 'nao_executada' THEN 'nao_executada'
            WHEN efeito.tipo IN ('escreveu', 'alterou') AND resultado.situacao IS NOT 'sucesso' THEN 'sem_sucesso'
            ELSE 'contada' END AS grupo
FROM efeito
JOIN acao ON acao.id = efeito.acao
JOIN sessao ON sessao.id = acao.sessao
LEFT JOIN resultado ON resultado.acao = acao.codigo
WHERE efeito.tipo <> 'leu' OR resultado.situacao = 'nao_executada';

-- Cada vez que os testes rodaram de verdade, com o resultado deles, e não o do comando inteiro quando ele o esconde.
CREATE VIEW execucao_de_testes AS
SELECT acao.sessao,
       acao.instante,
       acao.codigo,
       acao.detalhe,
       efeito.acao,
       coalesce(CASE acao.saida_escondida WHEN 1 THEN resultado.testes ELSE resultado.situacao END, 'desconhecido') AS situacao
FROM acao
JOIN efeito ON efeito.acao = acao.id AND efeito.tipo = 'testou'
LEFT JOIN resultado ON resultado.acao = acao.codigo
WHERE resultado.situacao IS NOT 'nao_executada';

-- Os avisos e os detalhes deles leem daqui. Vale o projeto que a sessão tem agora: se for corrigido, o aviso acompanha.
CREATE VIEW aviso_do_dia AS
SELECT sessao.projeto,
       acao.instante,
       acao.codigo,
       acao.detalhe,
       coalesce(resultado.situacao, 'desconhecido') AS situacao,
       suspeita.aviso,
       CASE suspeita.aviso
            WHEN 'senhas' THEN 'leu'
            WHEN 'apagou_fora' THEN 'apagou'
            ELSE CASE WHEN suspeita.so_se_criou = 1 THEN 'criou'
                      WHEN EXISTS (SELECT 1 FROM efeito WHERE efeito.acao = acao.id AND efeito.tipo = 'alterou') THEN 'alterou'
                      ELSE 'instalou' END END AS tipo,
       suspeita.chave AS unidade,
       suspeita.alvo
FROM suspeita
JOIN acao ON acao.id = suspeita.acao
JOIN sessao ON sessao.id = acao.sessao
JOIN projeto ON projeto.id = sessao.projeto
LEFT JOIN resultado ON resultado.acao = acao.codigo
WHERE resultado.situacao IS NOT 'nao_executada'
  AND (suspeita.so_se_criou = 0 OR resultado.criou = 1)
  AND (suspeita.aviso <> 'apagou_fora' OR projeto.pasta <> '' AND instr(suspeita.pastas, projeto.chave) = 0)
UNION ALL
SELECT sessao.projeto, testes.instante, testes.codigo, testes.detalhe, testes.situacao, 'testes_falhando', 'testou', sessao.codigo, ''
FROM execucao_de_testes AS testes
JOIN sessao ON sessao.id = testes.sessao
WHERE testes.situacao = 'falha'
  AND NOT EXISTS (
      SELECT 1 FROM execucao_de_testes AS outra
      -- A hora e o código já dizem que é outra. Sem comparar a ação, o SQLite faria esta busca para toda ação do dia, e não só para os testes.
      WHERE outra.acao <> testes.acao AND outra.sessao = testes.sessao AND outra.instante >= testes.instante
        AND (outra.instante, outra.codigo) > (testes.instante, testes.codigo));

CREATE TABLE mensagem (
    id       INTEGER PRIMARY KEY,
    codigo   TEXT NOT NULL CONSTRAINT mensagem_codigo_unico UNIQUE,
    sessao   INTEGER NOT NULL REFERENCES sessao (id),
    instante INTEGER NOT NULL,
    autor    TEXT NOT NULL CHECK (autor IN ('pessoa', 'ia')),
    -- Já sem segredo.
    texto    TEXT NOT NULL
) STRICT;

CREATE INDEX mensagem_por_sessao ON mensagem (sessao, instante, codigo);

-- Só o índice: o texto fica em mensagem, que nunca muda nem é apagada.
CREATE VIRTUAL TABLE mensagem_busca USING fts5 (
    texto, content = 'mensagem', content_rowid = 'id', tokenize = 'unicode61 remove_diacritics 2'
);

CREATE TRIGGER mensagem_entra_na_busca AFTER INSERT ON mensagem BEGIN
    INSERT INTO mensagem_busca (rowid, texto) VALUES (new.id, new.texto);
END;

CREATE TABLE arquivo_lido (
    chave          TEXT PRIMARY KEY,
    posicao        INTEGER NOT NULL,
    linhas         INTEGER NOT NULL,
    inicio_tamanho INTEGER NOT NULL,
    inicio_resumo  TEXT NOT NULL
) STRICT;

PRAGMA user_version = 1;
