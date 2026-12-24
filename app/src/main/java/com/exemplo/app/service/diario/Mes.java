package com.exemplo.app.service.diario;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Set;

/**
 * Os dias de um mês que têm ações.
 *
 * @param anterior o último dia com ações antes deste mês; nulo é não ter
 * @param seguinte o primeiro depois dele; nulo é não ter
 */
public record Mes(YearMonth mes, Set<LocalDate> comAcoes, LocalDate anterior, LocalDate seguinte) {
}
