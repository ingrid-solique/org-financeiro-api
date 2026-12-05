package com.lab.orgfinanceiro.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public final class SettingsDtos {

    private SettingsDtos() {}

    public record SettingsResponse(int invoiceClosingDay, int invoiceDueDay) {}

    /** invoiceDueDay nulo mantém o valor atual. */
    public record UpdateSettingsRequest(
            @NotNull @Min(1) @Max(28) Integer invoiceClosingDay,
            @Min(1) @Max(28) Integer invoiceDueDay
    ) {}
}
