package com.exemplo.app.controller.dto;

import com.exemplo.app.service.diario.Mes;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** O calendário ao lado das páginas. Sem mês vizinho com ações, ele vem nulo. */
public record MesResposta(String nome, List<DiaDaSemana> diasDaSemana, List<List<Quadro>> semanas, LocalDate anterior,
        LocalDate seguinte) {

    private static final int DIAS_DA_SEMANA = 7;
    private static final Quadro VAZIO = new Quadro(null, null, false, false);

    public record DiaDaSemana(String letra, String nome) {
    }

    /** Um lugar do calendário. Antes do dia 1 e depois do último, não tem número nem data. */
    public record Quadro(Integer numero, LocalDate data, boolean comAcoes, boolean atual) {
    }

    /** @param atual o dia que a página mostra; nulo se ela não é de um dia */
    public static MesResposta de(Mes mes, LocalDate atual) {
        List<Quadro> quadros = new ArrayList<>();
        // A semana começa na segunda, que é o dia 1 do Java.
        for (int i = 1; i < mes.mes().atDay(1).getDayOfWeek().getValue(); i++) {
            quadros.add(VAZIO);
        }
        for (int numero = 1; numero <= mes.mes().lengthOfMonth(); numero++) {
            LocalDate data = mes.mes().atDay(numero);
            quadros.add(new Quadro(numero, data, mes.comAcoes().contains(data), data.equals(atual)));
        }
        while (quadros.size() % DIAS_DA_SEMANA != 0) {
            quadros.add(VAZIO);
        }
        List<List<Quadro>> semanas = new ArrayList<>();
        for (int i = 0; i < quadros.size(); i += DIAS_DA_SEMANA) {
            semanas.add(quadros.subList(i, i + DIAS_DA_SEMANA));
        }
        return new MesResposta(Textos.mes(mes.mes()), Arrays.stream(DayOfWeek.values()).map(Textos::diaDaSemana)
                .map(nome -> new DiaDaSemana(nome.substring(0, 1).toUpperCase(Textos.BRASIL), nome)).toList(), semanas,
                mes.anterior(), mes.seguinte());
    }
}
