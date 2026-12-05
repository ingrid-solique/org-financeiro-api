package com.lab.orgfinanceiro.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Lê o CSV da fatura do Nubank: colunas date,title,amount, valores em pt-BR
 * ("86,22" e "- 11.360,26"), campos opcionalmente entre aspas.
 * Linhas ruins não derrubam o arquivo: voltam com o motivo do erro.
 */
@Component
public class NubankCsvParser {

    static final int MAX_ROWS = 5000;
    private static final Pattern PLAIN_AMOUNT = Pattern.compile("^[+-]?\\d+(\\.\\d{1,2})?$");

    public record ParsedRow(int line, String raw, LocalDate date, String title, BigDecimal amount, String error) {
        public boolean valid() { return error == null; }
    }

    public List<ParsedRow> parse(String content) {
        List<String> lines = stripBom(content).lines().toList();
        int header = firstNonBlank(lines);
        if (header < 0 || !isHeader(lines.get(header))) {
            throw new IllegalArgumentException(
                    "Este arquivo não parece ser o CSV da fatura do Nubank (colunas esperadas: date, title, amount).");
        }
        List<ParsedRow> rows = new ArrayList<>();
        for (int i = header + 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            if (rows.size() >= MAX_ROWS) {
                throw new IllegalArgumentException("O arquivo tem mais de " + MAX_ROWS + " lançamentos.");
            }
            rows.add(parseLine(i + 1, lines.get(i)));
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("O arquivo não tem lançamentos.");
        }
        return rows;
    }

    /** Valor em pt-BR ("1.234,56") ou simples ("1234.56"); no máximo 2 casas decimais. */
    static BigDecimal parseAmount(String raw) {
        String text = raw.replaceAll("\\s+", "");
        if (text.contains(",")) {
            text = text.replace(".", "").replace(',', '.');
        } else if (!PLAIN_AMOUNT.matcher(text).matches()) {
            throw new NumberFormatException(raw); // "1.234" é ambíguo: não adivinhamos
        }
        try {
            return new BigDecimal(text).setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new NumberFormatException(raw);
        }
    }

    private ParsedRow parseLine(int number, String line) {
        List<String> fields = splitFields(line);
        if (fields.size() != 3) {
            return failed(number, line, "Esperava 3 colunas (date, title, amount), encontrei " + fields.size());
        }
        LocalDate date;
        try {
            date = LocalDate.parse(fields.get(0).trim());
        } catch (DateTimeParseException e) {
            return failed(number, line, "Data inválida: '" + fields.get(0).trim() + "'");
        }
        String title = fields.get(1).trim();
        if (title.isEmpty()) {
            return failed(number, line, "Descrição vazia");
        }
        try {
            return new ParsedRow(number, line, date, title, parseAmount(fields.get(2)), null);
        } catch (NumberFormatException e) {
            return failed(number, line, "Valor inválido: '" + fields.get(2).trim() + "'");
        }
    }

    private static ParsedRow failed(int number, String line, String error) {
        return new ParsedRow(number, line, null, null, null, error);
    }

    /** Divide uma linha CSV respeitando aspas e aspas duplas escapadas (""). */
    static List<String> splitFields(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static boolean isHeader(String line) {
        var fields = splitFields(line).stream().map(f -> f.trim().toLowerCase()).toList();
        return fields.equals(List.of("date", "title", "amount"));
    }

    private static int firstNonBlank(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).isBlank()) return i;
        }
        return -1;
    }

    private static String stripBom(String text) {
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }
}
