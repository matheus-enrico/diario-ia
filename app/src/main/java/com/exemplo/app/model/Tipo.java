package com.exemplo.app.model;

/** O que uma ação fez. */
public enum Tipo {
    /** Gravou o arquivo inteiro. Só o resultado, que pode chegar depois, diz se isso criou ou alterou. */
    ESCREVEU,
    CRIOU,
    ALTEROU,
    LEU,
    ACESSOU_SITE,
    OUTRO
}
