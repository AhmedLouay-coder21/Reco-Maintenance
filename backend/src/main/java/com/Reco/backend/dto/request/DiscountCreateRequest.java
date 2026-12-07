package com.Reco.backend.dto.request;

import com.Reco.backend.model.DiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DiscountCreateRequest {

    @NotBlank
    @Size(max = 32)
    private String code;

    @NotNull
    private DiscountType type;

    @NotNull
    @DecimalMin(value = "0.01", inclusive = true)
    private BigDecimal value;

    @DecimalMin(value = "0.00", inclusive = true)
    private BigDecimal minSubtotal;

    @DecimalMin(value = "0.01", inclusive = true)
    private BigDecimal maxDiscountAmount;

    private Instant startsAt;

    private Instant endsAt;

    @Min(1)
    private Integer usageLimit;

    private Boolean active;
}
