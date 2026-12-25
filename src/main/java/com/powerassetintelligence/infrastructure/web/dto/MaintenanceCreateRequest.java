package com.powerassetintelligence.infrastructure.web.dto;

import com.powerassetintelligence.domain.model.MaintenanceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record MaintenanceCreateRequest(
        @NotNull(message = "Repair date is required")
        @PastOrPresent(message = "Repair date cannot be in the future")
        LocalDate repairDate,

        @NotNull(message = "Maintenance type is required")
        MaintenanceType maintenanceType,

        @NotBlank(message = "Description is required")
        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @NotNull(message = "Repair cost is required")
        @PositiveOrZero(message = "Repair cost must be zero or positive")
        BigDecimal repairCost,

        @Size(max = 64, message = "Failure code must not exceed 64 characters")
        String failureCode,

        @NotBlank(message = "Performed by is required")
        @Size(max = 255, message = "Performed by must not exceed 255 characters")
        String performedBy,

        List<
                @NotBlank(message = "Replaced component must not be blank")
                @Size(max = 255, message = "Replaced component must not exceed 255 characters")
                String> replacedComponents
) {
}
