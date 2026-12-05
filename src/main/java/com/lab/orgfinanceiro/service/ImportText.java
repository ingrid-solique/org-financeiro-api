package com.lab.orgfinanceiro.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tratamento de texto das linhas importadas. */
final class ImportText {

    private static final Pattern INSTALLMENT =
            Pattern.compile("\\s*-?\\s*Parcela\\s+(\\d{1,3})/(\\d{1,3})\\s*$", Pattern.CASE_INSENSITIVE);

    private ImportText() {}

    record Split(String description, String installmentInfo) {}

    /** "Azul Seguros - Parcela 2/10" vira descrição "Azul Seguros" e parcela "2/10". */
    static Split splitInstallment(String title) {
        Matcher matcher = INSTALLMENT.matcher(title);
        if (matcher.find()) {
            String description = title.substring(0, matcher.start()).trim();
            if (!description.isEmpty()) {
                return new Split(description, matcher.group(1) + "/" + matcher.group(2));
            }
        }
        return new Split(title.trim(), null);
    }

    /** Minúsculas e sem acentos. */
    static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    /** Chave do estabelecimento: "Pg *Joao e Maria" e "PG JOAO E MARIA" dão a mesma chave. */
    static String merchantKey(String description) {
        return fold(description).replaceAll("[^a-z0-9]+", " ").trim();
    }

    static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** Nome do arquivo sem pasta e com tamanho limitado (o nome vem do cliente). */
    static String baseName(String fileName) {
        if (fileName == null || fileName.isBlank()) return "importacao.csv";
        String name = fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1);
        return truncate(name.isBlank() ? "importacao.csv" : name, 200);
    }
}
