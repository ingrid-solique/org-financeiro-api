package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.api.dto.SettingsDtos.SettingsResponse;
import com.lab.orgfinanceiro.api.dto.SettingsDtos.UpdateSettingsRequest;
import com.lab.orgfinanceiro.domain.Settings;
import com.lab.orgfinanceiro.repository.SettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class SettingsService {

    private final SettingsRepository settingsRepository;

    public SettingsService(SettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Transactional(readOnly = true)
    public SettingsResponse get() {
        return toResponse(load());
    }

    @Transactional
    public SettingsResponse update(UpdateSettingsRequest request) {
        var settings = load();
        settings.setInvoiceClosingDay(request.invoiceClosingDay());
        if (request.invoiceDueDay() != null) {
            settings.setInvoiceDueDay(request.invoiceDueDay());
        }
        return toResponse(settings);
    }

    /**
     * Regra de fechamento de fatura:
     *   - compra no dia <= closingDay → fatura do mesmo mês, paga no mês seguinte
     *   - compra no dia >  closingDay → fatura do mês seguinte, paga no subsequente
     *
     * @param purchaseDate data da compra
     * @return mês de pagamento no formato 'YYYY-MM'
     */
    @Transactional(readOnly = true)
    public String calculatePaymentMonth(LocalDate purchaseDate) {
        int closingDay = load().getInvoiceClosingDay();
        YearMonth base = YearMonth.from(purchaseDate);
        YearMonth invoiceMonth = purchaseDate.getDayOfMonth() <= closingDay ? base : base.plusMonths(1);
        YearMonth paymentMonth = invoiceMonth.plusMonths(1);
        return formatMonth(paymentMonth);
    }

    public static String formatMonth(YearMonth ym) {
        return String.format("%04d-%02d", ym.getYear(), ym.getMonthValue());
    }

    private Settings load() {
        return settingsRepository.findById(1L)
                .orElseThrow(() -> new IllegalStateException("Configurações não encontradas. Verifique a migration V1."));
    }

    private SettingsResponse toResponse(Settings s) {
        return new SettingsResponse(s.getInvoiceClosingDay(), s.getInvoiceDueDay());
    }
}
