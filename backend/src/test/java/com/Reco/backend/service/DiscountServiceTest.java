package com.Reco.backend.service;

import com.Reco.backend.dto.request.DiscountCreateRequest;
import com.Reco.backend.dto.request.DiscountUpdateRequest;
import com.Reco.backend.dto.response.DiscountResponse;
import com.Reco.backend.dto.response.DiscountValidationResponse;
import com.Reco.backend.exception.InvalidDiscountException;
import com.Reco.backend.model.Discount;
import com.Reco.backend.model.DiscountType;
import com.Reco.backend.model.Role;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.DiscountRepository;
import com.Reco.backend.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DiscountServiceTest {

    @Autowired private DiscountService discountService;
    @Autowired private DiscountRepository discounts;
    @Autowired private com.Reco.backend.repository.UserRepository users;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void percentCodePreviewRoundsHalfUpAndShowsTotal() {
        TestFixtures.authenticate(customer("percent@test.com"));
        TestFixtures.discount(discounts, "SAVE10", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);

        DiscountValidationResponse preview = discountService.validate(" save10 ", new BigDecimal("59.98"));

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getCode()).isEqualTo("SAVE10");
        assertThat(preview.getSubtotal()).isEqualByComparingTo("59.98");
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("6.00");
        assertThat(preview.getTotalAmount()).isEqualByComparingTo("53.98");
        assertThat(preview.getMessage()).isEqualTo("10% off your order");
    }

    @Test
    void fixedDiscountIsCappedAtSubtotal() {
        TestFixtures.authenticate(customer("fixed@test.com"));
        TestFixtures.discount(discounts, "BIG", DiscountType.FIXED,
                new BigDecimal("100.00"), BigDecimal.ZERO, null, null);

        DiscountValidationResponse preview = discountService.validate("BIG", new BigDecimal("59.98"));

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("59.98");
        assertThat(preview.getTotalAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    void percentDiscountHonoursMaximumAmount() {
        TestFixtures.authenticate(customer("cap@test.com"));
        TestFixtures.discount(discounts, "CAP5", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5.00"), null);

        DiscountValidationResponse preview = discountService.validate("CAP5", new BigDecimal("100.00"));

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("5.00");
        assertThat(preview.getTotalAmount()).isEqualByComparingTo("95.00");
    }

    @Test
    void percentageRoundingIsHalpUpToScaleTwo() {
        TestFixtures.authenticate(customer("round@test.com"));
        TestFixtures.discount(discounts, "TEN", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);

        DiscountValidationResponse preview = discountService.validate("TEN", new BigDecimal("33.35"));

        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("3.34");
        assertThat(preview.getTotalAmount()).isEqualByComparingTo("30.01");
    }

    @Test
    void minimumSubtotalIsEnforced() {
        TestFixtures.authenticate(customer("min@test.com"));
        TestFixtures.discount(discounts, "MIN50", DiscountType.PERCENT,
                new BigDecimal("10"), new BigDecimal("50.00"), null, null);

        DiscountValidationResponse preview = discountService.validate("MIN50", new BigDecimal("40.00"));

        assertThat(preview.isEligible()).isFalse();
        assertThat(preview.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(preview.getTotalAmount()).isEqualByComparingTo("40.00");
        assertThat(preview.getMessage()).contains("minimum subtotal");
    }

    @Test
    void inactiveExpiredAndFutureCodesAreRejected() {
        TestFixtures.authenticate(customer("state@test.com"));

        Discount inactive = TestFixtures.discount(discounts, "OFF", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);
        inactive.setActive(false);
        discounts.save(inactive);

        Discount expired = TestFixtures.discount(discounts, "OLD", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);
        expired.setStartsAt(Instant.now().minus(5, ChronoUnit.DAYS));
        expired.setEndsAt(Instant.now().minus(1, ChronoUnit.DAYS));
        discounts.save(expired);

        Discount future = TestFixtures.discount(discounts, "SOON", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);
        future.setStartsAt(Instant.now().plus(1, ChronoUnit.DAYS));
        discounts.save(future);

        assertThat(discountService.validate("OFF", BigDecimal.TEN).getMessage()).contains("not active");
        assertThat(discountService.validate("OLD", BigDecimal.TEN).getMessage()).contains("expired");
        assertThat(discountService.validate("SOON", BigDecimal.TEN).getMessage()).contains("not active yet");
    }

    @Test
    void unknownCodeIsRejectedWithoutRevealingAnything() {
        TestFixtures.authenticate(customer("unknown@test.com"));

        DiscountValidationResponse preview = discountService.validate("NOPE", BigDecimal.TEN);

        assertThat(preview.isEligible()).isFalse();
        assertThat(preview.getMessage()).isEqualTo("Invalid discount code");
    }

    @Test
    void createNormalisesTheCodeAndStartsAtZeroRedemptions() {
        DiscountResponse created = discountService.create(new DiscountCreateRequest(
                " save10 ", DiscountType.PERCENT, new BigDecimal("10"),
                null, null, null, null, null, null));

        assertThat(created.getCode()).isEqualTo("SAVE10");
        assertThat(created.getRedemptionCount()).isZero();
        assertThat(created.isActive()).isTrue();
        assertThat(discountService.list())
                .extracting(DiscountResponse::getCode)
                .contains("SAVE10");
    }

    @Test
    void duplicateCodesAreRejected() {
        discountService.create(new DiscountCreateRequest(
                "SAVE10", DiscountType.PERCENT, new BigDecimal("10"),
                null, null, null, null, null, null));

        assertThatThrownBy(() -> discountService.create(new DiscountCreateRequest(
                "save10", DiscountType.PERCENT, new BigDecimal("5"),
                null, null, null, null, null, null)))
                .isInstanceOf(InvalidDiscountException.class)
                .hasMessage("Discount code already exists");
    }

    @Test
    void updateChangesTheActiveFlag() {
        Discount discount = TestFixtures.discount(discounts, "TOGGLE", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);

        DiscountResponse updated = discountService.update(discount.getId(), new DiscountUpdateRequest(
                null, null, null, null, null, null, null, null, false));

        assertThat(updated.isActive()).isFalse();
    }

    private User customer(String email) {
        return TestFixtures.user(users, email, Role.CUSTOMER);
    }
}
