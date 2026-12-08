package com.Reco.backend.dto.response;

import com.Reco.backend.model.DiscountType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DiscountValidationResponse {

    private String code;
    private DiscountType type;
    private BigDecimal value;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private boolean eligible;
    private String message;
}
