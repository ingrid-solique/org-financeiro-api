package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.service.NubankCsvParser.ParsedRow;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Parser puro (sem Spring). O primeiro teste lê o arquivo real do Nubank. */
class NubankCsvParserTests {

    private final NubankCsvParser parser = new NubankCsvParser();

    @Test
    void leOArquivoRealDoNubank() throws IOException {
        String content;
        try (var in = getClass().getResourceAsStream("/samples/Nubank_2027-01-08.csv")) {
            content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        List<ParsedRow> rows = parser.parse(content);

        assertThat(rows).hasSize(21).allMatch(ParsedRow::valid);
        assertThat(rows.get(0).date()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(rows.get(0).title()).isEqualTo("Sympla*Oaf Sports Bras");
        assertThat(rows.get(0).amount()).isEqualByComparingTo("86.22");
        assertThat(rows.get(1).title()).isEqualTo("Pagamento recebido");
        assertThat(rows.get(1).amount()).isEqualByComparingTo("-11360.26");
        BigDecimal compras = rows.stream().map(ParsedRow::amount).filter(a -> a.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(compras).isEqualByComparingTo("2315.23");
    }

    @Test
    void interpretaValoresEmPtBr() {
        assertThat(NubankCsvParser.parseAmount("86,22")).isEqualByComparingTo("86.22");
        assertThat(NubankCsvParser.parseAmount("- 11.360,26")).isEqualByComparingTo("-11360.26");
        assertThat(NubankCsvParser.parseAmount("1.234.567,80")).isEqualByComparingTo("1234567.80");
        assertThat(NubankCsvParser.parseAmount("15,00")).isEqualByComparingTo("15");
        assertThat(NubankCsvParser.parseAmount("12.5")).isEqualByComparingTo("12.50");
    }

    @Test
    void rejeitaValoresAmbiguosOuInvalidos() {
        assertThatThrownBy(() -> NubankCsvParser.parseAmount("1.234")).isInstanceOf(NumberFormatException.class);
        assertThatThrownBy(() -> NubankCsvParser.parseAmount("abc")).isInstanceOf(NumberFormatException.class);
        assertThatThrownBy(() -> NubankCsvParser.parseAmount("1,234")).isInstanceOf(NumberFormatException.class);
        assertThatThrownBy(() -> NubankCsvParser.parseAmount("1,2,3")).isInstanceOf(NumberFormatException.class);
    }

    @Test
    void respeitaVirgulaEAspasDentroDoTitulo() {
        var rows = parser.parse("date,title,amount\n2099-01-05,\"Loja, Filial \"\"Centro\"\"\",\"10,00\"\n");

        assertThat(rows.get(0).title()).isEqualTo("Loja, Filial \"Centro\"");
    }

    @Test
    void aceitaBomEFimDeLinhaWindows() {
        var rows = parser.parse("\uFEFFdate,title,amount\r\n2099-01-05,A,\"1,00\"\r\n\r\n2099-01-06,B,\"2,00\"\r\n");

        assertThat(rows).hasSize(2).allMatch(ParsedRow::valid);
    }

    @Test
    void linhaRuimVoltaComMotivoSemDerrubarOArquivo() {
        var rows = parser.parse("date,title,amount\n2099-13-40,A,\"1,00\"\n2099-01-06,B,xx\n2099-01-07,C\n2099-01-08,D,\"3,00\"\n");

        assertThat(rows.get(0).error()).contains("Data inválida");
        assertThat(rows.get(1).error()).contains("Valor inválido");
        assertThat(rows.get(2).error()).contains("3 colunas");
        assertThat(rows.get(3).valid()).isTrue();
    }

    @Test
    void rejeitaArquivoQueNaoEDoNubank() {
        assertThatThrownBy(() -> parser.parse("nome,valor\nx,1\n")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parser.parse("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parser.parse("date,title,amount\n")).isInstanceOf(IllegalArgumentException.class);
    }
}
