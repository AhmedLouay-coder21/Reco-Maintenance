package com.Reco.backend.service;

import com.Reco.backend.dto.request.PaymentProcessRequest;
import com.Reco.backend.dto.response.DiscountValidationResponse;
import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.dto.response.PaymentResponse;
import com.Reco.backend.exception.InvalidDiscountException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.support.TestFixtures;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DiscountOrderIntegrationTest {

    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private DiscountService discountService;
    @Autowired private OrderRepository orders;
    @Autowired private OrderItemRepository orderItems;
    @Autowired private PaymentRepository payments;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private CartRepository carts;
    @Autowired private CartItemRepository cartItems;
    @Autowired private DiscountRepository discounts;
    @Autowired private DiscountRedemptionRepository redemptions;
    @Autowired private EntityManager entityManager;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void orderStoresTheBreakdownAndDiscountedPaymentCompletesIt() {
        User user = TestFixtures.user(users, "buyer@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products,
                TestFixtures.category(categories), 5, new BigDecimal("29.99"));
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 2);
        Discount save10 = TestFixtures.discount(discounts, "SAVE10", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);
        TestFixtures.authenticate(user);

        OrderResponse order = orderService.createOrder("save10");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getSubtotal()).isEqualByComparingTo("59.98");
        assertThat(order.getDiscountAmount()).isEqualByComparingTo("6.00");
        assertThat(order.getDiscountCode()).isEqualTo("SAVE10");
        assertThat(order.getTotalAmount()).isEqualByComparingTo("53.98");

        assertThat(discounts.findById(save10.getId()).orElseThrow().getRedemptionCount()).isEqualTo(1);
        Order saved = orders.findById(order.getId()).orElseThrow();
        assertThat(redemptions.findByOrder(saved)).hasSize(1);

        PaymentResponse payment = paymentService.processPayment(order.getId(),
                new PaymentProcessRequest(new BigDecimal("53.98"),
                        PaymentMethod.CREDIT_CARD, "4111111111111111"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.COMPLETED);
        assertThat(payments.findById(payment.getId()).orElseThrow().getAmount())
                .isEqualByComparingTo("53.98");
    }

    @Test
    void anInvalidCodeLeavesStockAndOrdersUntouched() {
        User user = TestFixtures.user(users, "badcode@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 5);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 2);
        TestFixtures.authenticate(user);
        long before = orders.count();

        assertThatThrownBy(() -> orderService.createOrder("NOPE"))
                .isInstanceOf(InvalidDiscountException.class)
                .hasMessage("Invalid discount code");

        assertThat(orders.count()).isEqualTo(before);
        assertThat(products.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    @Test
    void theSameCustomerCannotRedeemTheSameCodeTwice() {
        User user = TestFixtures.user(users, "twice@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 10);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 1);
        TestFixtures.discount(discounts, "ONCE", DiscountType.FIXED,
                new BigDecimal("2.00"), BigDecimal.ZERO, null, null);
        TestFixtures.authenticate(user);

        orderService.createOrder("ONCE");

        assertThatThrownBy(() -> orderService.createOrder("ONCE"))
                .isInstanceOf(InvalidDiscountException.class)
                .hasMessage("You have already used this discount code");
    }

    @Test
    void cancellingAnExpiredOrderReleasesTheCoupon() {
        User user = TestFixtures.user(users, "release@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 5);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 1);
        Discount discount = TestFixtures.discount(discounts, "REUSE", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, null);
        TestFixtures.authenticate(user);

        OrderResponse order = orderService.createOrder("REUSE");
        entityManager.flush();
        entityManager.createNativeQuery("update orders set created_at = ? where id = ?")
                .setParameter(1, Timestamp.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .setParameter(2, order.getId())
                .executeUpdate();
        entityManager.clear();

        orderService.cancelExpiredOrders();

        assertThat(orders.findById(order.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CANCELLED);
        assertThat(discounts.findById(discount.getId()).orElseThrow().getRedemptionCount()).isZero();
        assertThat(redemptions.findByOrder(orders.findById(order.getId()).orElseThrow())).isEmpty();

        DiscountValidationResponse preview = discountService.validate("REUSE", new BigDecimal("10.00"));
        assertThat(preview.isEligible()).isTrue();
    }
}
