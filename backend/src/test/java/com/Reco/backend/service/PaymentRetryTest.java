package com.Reco.backend.service;

import com.Reco.backend.dto.request.PaymentProcessRequest;
import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.dto.response.PaymentResponse;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PaymentRetryTest {

    @Autowired private OrderService orderService;
    @Autowired private PaymentService paymentService;
    @Autowired private OrderRepository orders;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private CartRepository carts;
    @Autowired private CartItemRepository cartItems;
    @Autowired private PaymentRepository payments;

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void failedPaymentKeepsTheCartAndCanBeRetried() {
        User user = TestFixtures.user(users, "pay@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 5);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 1);
        TestFixtures.authenticate(user);

        OrderResponse order = orderService.createOrder();
        PaymentResponse failed = paymentService.processPayment(order.getId(),
                new PaymentProcessRequest(new BigDecimal("10.00"), PaymentMethod.CREDIT_CARD, "4111111111110000"));

        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(cartItems.findByCart(cart)).hasSize(1);

        PaymentResponse retried = paymentService.processPayment(order.getId(),
                new PaymentProcessRequest(new BigDecimal("10.00"), PaymentMethod.CREDIT_CARD, "4111111111111111"));

        assertThat(retried.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(orders.findById(order.getId()).orElseThrow().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(cartItems.findByCart(cart)).isEmpty();
        assertThat(payments.findAll()).filteredOn(p -> p.getOrder().getId().equals(order.getId())).hasSize(1);
    }
}