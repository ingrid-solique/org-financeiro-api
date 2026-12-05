package com.lab.orgfinanceiro.service;

import java.time.YearMonth;
import java.util.regex.Pattern;

/** Utilitário para o parâmetro de mês no formato YYYY-MM. */
final class Months {

    private static final Pattern FORMAT = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    private Months() {}

    static YearMonth parse(String month) {
        if (month == null || !FORMAT.matcher(month).matches()) {
            throw new IllegalArgumentException("Parâmetro 'month' obrigatório no formato YYYY-MM, ex: 2026-12");
        }
        return YearMonth.parse(month);
    }

    static String format(YearMonth ym) {
        return String.format("%04d-%02d", ym.getYear(), ym.getMonthValue());
    }
}
