package com.Reco.backend.service;

import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.support.TestFixtures;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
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
class OrderLifecycleTest {

    @Autowired private OrderService orderService;
    @Autowired private OrderRepository orders;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private CartRepository carts;
    @Autowired private CartItemRepository cartItems;
    @Autowired private NotificationRepository notifications;
    @Autowired private EntityManager entityManager;

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        ReflectionTestUtils.setField(orderService, "cancelAfterMinutes", 30L);
    }

    @Test
    void createOrderKeepsTheCartUntilPaymentSucceeds() {
        User user = TestFixtures.user(users, "order@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 5);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 2);
        TestFixtures.authenticate(user);

        OrderResponse order = orderService.createOrder();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(cartItems.findByCart(cart)).hasSize(1);
        // MR-14 uses a bulk UPDATE for stock, so clear the persistence context
        // before reading the new value through findById.
        entityManager.clear();
        assertThat(products.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(3);
    }

    @Test
    void expiredUnpaidOrdersAreCancelledWhileCompletedOrdersAreUntouched() {
        User user = TestFixtures.user(users, "cancel@test.com", Role.CUSTOMER);
        Order pending = orders.save(Order.builder()
                .user(user).status(OrderStatus.PENDING).totalAmount(BigDecimal.TEN).build());
        Order completed = orders.save(Order.builder()
                .user(user).status(OrderStatus.COMPLETED).totalAmount(BigDecimal.TEN).build());
        backdate(pending);
        backdate(completed);
        entityManager.clear();
        ReflectionTestUtils.setField(orderService, "cancelAfterMinutes", 1L);

        orderService.cancelExpiredOrders();

        assertThat(orders.findById(pending.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CANCELLED);
        assertThat(orders.findById(completed.getId()).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.COMPLETED);
        assertThat(notifications.findAll()).anyMatch(n ->
                n.getOrder().getId().equals(pending.getId()) && n.getOrderStatus() == OrderStatus.CANCELLED);
    }

    @Test
    void aCustomerCannotReadAnotherCustomersOrder() {
        User owner = TestFixtures.user(users, "owner@test.com", Role.CUSTOMER);
        User other = TestFixtures.user(users, "other@test.com", Role.CUSTOMER);
        Order order = orders.save(Order.builder()
                .user(owner).status(OrderStatus.PENDING).totalAmount(BigDecimal.TEN).build());
        TestFixtures.authenticate(other);

        assertThatThrownBy(() -> orderService.getOrderById(order.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void backdate(Order order) {
        entityManager.createNativeQuery("update orders set created_at = ? where id = ?")
                .setParameter(1, Timestamp.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .setParameter(2, order.getId())
                .executeUpdate();
    }
}