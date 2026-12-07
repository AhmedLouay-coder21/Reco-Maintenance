package com.Reco.backend.service;

import com.Reco.backend.dto.request.DiscountCreateRequest;
import com.Reco.backend.dto.request.DiscountUpdateRequest;
import com.Reco.backend.dto.response.DiscountResponse;
import com.Reco.backend.dto.response.DiscountValidationResponse;
import com.Reco.backend.exception.InvalidDiscountException;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.DiscountRedemptionRepository;
import com.Reco.backend.repository.DiscountRepository;
import com.Reco.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional
public class DiscountService {

    private static final String UNKNOWN_CODE_MESSAGE = "Invalid discount code";

    private final DiscountRepository discountRepository;
    private final DiscountRedemptionRepository redemptionRepository;
    private final UserRepository userRepository;

    @Value("${app.discounts.validate-rate-limit-per-minute:20}")
    private int validateRateLimitPerMinute;

    @PersistenceContext
    private EntityManager entityManager;

    /** In-memory, single-instance bucket; documented as a limitation like the chat rate limit. */
    private final Map<Long, Deque<Instant>> validateRequests = new ConcurrentHashMap<>();

    public DiscountService(DiscountRepository discountRepository,
                           DiscountRedemptionRepository redemptionRepository,
                           UserRepository userRepository) {
        this.discountRepository = discountRepository;
        this.redemptionRepository = redemptionRepository;
        this.userRepository = userRepository;
    }

    // ---------------------------------------------------------------- admin

    public DiscountResponse create(DiscountCreateRequest request) {
        String code = normalize(request.getCode());
        discountRepository.findByCode(code).ifPresent(existing -> {
            throw new InvalidDiscountException("Discount code already exists");
        });

        Discount discount = Discount.builder()
                .code(code)
                .type(request.getType())
                .value(request.getValue())
                .minSubtotal(request.getMinSubtotal() == null ? BigDecimal.ZERO : request.getMinSubtotal())
                .maxDiscountAmount(request.getMaxDiscountAmount())
                .startsAt(request.getStartsAt())
                .endsAt(request.getEndsAt())
                .usageLimit(request.getUsageLimit())
                .active(request.getActive() == null || request.getActive())
                .build();

        validateDefinition(discount);
        return toResponse(discountRepository.save(discount));
    }

    @Transactional(readOnly = true)
    public List<DiscountResponse> list() {
        return discountRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public DiscountResponse update(Long id, DiscountUpdateRequest request) {
        Discount discount = discountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Discount not found"));

        if (request.getCode() != null) {
            String code = normalize(request.getCode());
            discountRepository.findByCode(code).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new InvalidDiscountException("Discount code already exists");
                }
            });
            discount.setCode(code);
        }
        if (request.getType() != null) {
            discount.setType(request.getType());
        }
        if (request.getValue() != null) {
            discount.setValue(request.getValue());
        }
        if (request.getMinSubtotal() != null) {
            discount.setMinSubtotal(request.getMinSubtotal());
        }
        if (request.getMaxDiscountAmount() != null) {
            discount.setMaxDiscountAmount(request.getMaxDiscountAmount());
        }
        if (request.getStartsAt() != null) {
            discount.setStartsAt(request.getStartsAt());
        }
        if (request.getEndsAt() != null) {
            discount.setEndsAt(request.getEndsAt());
        }
        if (request.getUsageLimit() != null) {
            discount.setUsageLimit(request.getUsageLimit());
        }
        if (request.getActive() != null) {
            discount.setActive(request.getActive());
        }

        validateDefinition(discount);
        return toResponse(discountRepository.save(discount));
    }

    // ------------------------------------------------------------ validation

    @Transactional(readOnly = true)
    public DiscountValidationResponse validate(String rawCode, BigDecimal subtotal) {
        User user = getCurrentUser();
        checkValidateRateLimit(user.getId());

        Discount discount = discountRepository.findByCode(normalize(rawCode)).orElse(null);
        if (discount == null) {
            return ineligible(normalize(rawCode), subtotal, UNKNOWN_CODE_MESSAGE);
        }

        Evaluation evaluation = evaluate(discount, subtotal, user);
        if (!evaluation.eligible()) {
            return ineligible(discount.getCode(), subtotal, evaluation.message());
        }

        return new DiscountValidationResponse(
                discount.getCode(),
                discount.getType(),
                discount.getValue(),
                scale(subtotal),
                evaluation.amount(),
                scale(subtotal.subtract(evaluation.amount())),
                true,
                evaluation.message()
        );
    }

    /**
     * Validates a code before stock is deducted. Redemption itself is recorded
     * by {@link #redeem} once the order row exists.
     */
    @Transactional(readOnly = true)
    public AppliedDiscount applyToOrder(String rawCode, BigDecimal subtotal, User user) {
        String code = normalize(rawCode);
        Discount discount = discountRepository.findByCode(code)
                .orElseThrow(() -> new InvalidDiscountException(UNKNOWN_CODE_MESSAGE));

        Evaluation evaluation = evaluate(discount, subtotal, user);
        if (!evaluation.eligible()) {
            throw new InvalidDiscountException(evaluation.message());
        }

        return new AppliedDiscount(discount.getCode(), evaluation.amount());
    }

    /**
     * Locks the discount row, re-validates it and records the redemption in the
     * caller's transaction. Returns the final discount amount.
     */
    public BigDecimal redeem(String code, BigDecimal subtotal, User user, Order order) {
        Discount discount = discountRepository.findByCodeForUpdate(normalize(code))
                .orElseThrow(() -> new InvalidDiscountException(UNKNOWN_CODE_MESSAGE));
        // The code may already be in this persistence context from applyToOrder();
        // refresh after locking so the usage counter is the committed one.
        entityManager.refresh(discount);

        Evaluation evaluation = evaluate(discount, subtotal, user);
        if (!evaluation.eligible()) {
            throw new InvalidDiscountException(evaluation.message());
        }

        discount.setRedemptionCount(discount.getRedemptionCount() + 1);
        discountRepository.save(discount);

        redemptionRepository.save(DiscountRedemption.builder()
                .discount(discount)
                .user(user)
                .order(order)
                .amount(evaluation.amount())
                .build());

        return evaluation.amount();
    }

    /** Releases the coupon attached to a cancelled order so it can be used again. */
    public void releaseRedemption(Order order) {
        List<DiscountRedemption> redemptions = redemptionRepository.findByOrder(order);
        for (DiscountRedemption redemption : redemptions) {
            discountRepository.findByIdForUpdate(redemption.getDiscount().getId())
                    .ifPresent(discount -> {
                        entityManager.refresh(discount);
                        discount.setRedemptionCount(Math.max(0, discount.getRedemptionCount() - 1));
                        discountRepository.save(discount);
                    });
            redemptionRepository.delete(redemption);
        }
    }

    // -------------------------------------------------------------- internals

    private Evaluation evaluate(Discount discount, BigDecimal subtotal, User user) {
        if (!discount.isActive()) {
            return Evaluation.rejected("This discount code is not active");
        }

        Instant now = Instant.now();
        if (discount.getStartsAt() != null && now.isBefore(discount.getStartsAt())) {
            return Evaluation.rejected("This discount code is not active yet");
        }
        if (discount.getEndsAt() != null && now.isAfter(discount.getEndsAt())) {
            return Evaluation.rejected("This discount code has expired");
        }

        BigDecimal minimum = discount.getMinSubtotal() == null ? BigDecimal.ZERO : discount.getMinSubtotal();
        if (scale(subtotal).compareTo(scale(minimum)) < 0) {
            return Evaluation.rejected("This code requires a minimum subtotal of $"
                    + money(minimum));
        }

        if (discount.getUsageLimit() != null && discount.getRedemptionCount() >= discount.getUsageLimit()) {
            return Evaluation.rejected("This discount code has reached its usage limit");
        }

        if (redemptionRepository.findByDiscountAndUser(discount, user).isPresent()) {
            return Evaluation.rejected("You have already used this discount code");
        }

        BigDecimal amount = calculate(discount, subtotal);
        return new Evaluation(true, amount, discountMessage(discount, amount));
    }

    private BigDecimal calculate(Discount discount, BigDecimal subtotal) {
        BigDecimal base = scale(subtotal);
        BigDecimal amount;

        if (discount.getType() == DiscountType.PERCENT) {
            amount = base.multiply(discount.getValue())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (discount.getMaxDiscountAmount() != null
                    && amount.compareTo(scale(discount.getMaxDiscountAmount())) > 0) {
                amount = scale(discount.getMaxDiscountAmount());
            }
        } else {
            amount = scale(discount.getValue());
        }

        if (amount.compareTo(base) > 0) {
            amount = base;
        }
        return amount.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private void validateDefinition(Discount discount) {
        if (discount.getCode() == null || discount.getCode().isBlank()) {
            throw new InvalidDiscountException("Discount code is required");
        }
        if (discount.getType() == null) {
            throw new InvalidDiscountException("Discount type is required");
        }
        if (discount.getValue() == null || discount.getValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidDiscountException("Discount value must be positive");
        }
        if (discount.getType() == DiscountType.PERCENT
                && discount.getValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidDiscountException("Percentage discount cannot exceed 100");
        }
        if (discount.getMinSubtotal() != null && discount.getMinSubtotal().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidDiscountException("Minimum subtotal cannot be negative");
        }
        if (discount.getMaxDiscountAmount() != null
                && discount.getMaxDiscountAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidDiscountException("Maximum discount amount must be positive");
        }
        if (discount.getStartsAt() != null && discount.getEndsAt() != null
                && !discount.getStartsAt().isBefore(discount.getEndsAt())) {
            throw new InvalidDiscountException("Discount start must be before its end");
        }
    }

    private void checkValidateRateLimit(Long userId) {
        Instant cutoff = Instant.now().minus(1, ChronoUnit.MINUTES);
        Deque<Instant> bucket = validateRequests.computeIfAbsent(userId, key -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) {
                bucket.pollFirst();
            }
            if (bucket.size() >= validateRateLimitPerMinute) {
                throw new InvalidDiscountException(
                        "Too many discount code checks. Please wait a minute and try again.");
            }
            bucket.addLast(Instant.now());
        }
    }

    private DiscountValidationResponse ineligible(String code, BigDecimal subtotal, String message) {
        return new DiscountValidationResponse(
                code,
                null,
                null,
                scale(subtotal),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                scale(subtotal),
                false,
                message
        );
    }

    private String discountMessage(Discount discount, BigDecimal amount) {
        if (discount.getType() == DiscountType.PERCENT) {
            return discount.getValue().stripTrailingZeros().toPlainString() + "% off your order";
        }
        return "$" + money(amount) + " off your order";
    }

    private DiscountResponse toResponse(Discount discount) {
        return new DiscountResponse(
                discount.getId(),
                discount.getCode(),
                discount.getType(),
                discount.getValue(),
                discount.getMinSubtotal(),
                discount.getMaxDiscountAmount(),
                discount.getStartsAt(),
                discount.getEndsAt(),
                discount.getUsageLimit(),
                discount.getRedemptionCount(),
                discount.isActive(),
                discount.getCreatedAt()
        );
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    private static BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static String money(BigDecimal value) {
        return scale(value).toPlainString();
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public record AppliedDiscount(String code, BigDecimal amount) {
    }

    private record Evaluation(boolean eligible, BigDecimal amount, String message) {

        static Evaluation rejected(String message) {
            return new Evaluation(false, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), message);
        }
    }
}
