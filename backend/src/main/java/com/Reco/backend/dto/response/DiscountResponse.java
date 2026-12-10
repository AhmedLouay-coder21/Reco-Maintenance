package com.Reco.backend.dto.response;

import com.Reco.backend.model.DiscountType;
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
public class DiscountResponse {

    private Long id;
    private String code;
    private DiscountType type;
    private BigDecimal value;
    private BigDecimal minSubtotal;
    private BigDecimal maxDiscountAmount;
    private Instant startsAt;
    private Instant endsAt;
    private Integer usageLimit;
    private int redemptionCount;
    private boolean active;
    private Instant createdAt;
}
