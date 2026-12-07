package com.Reco.backend.service;

import com.Reco.backend.exception.InvalidDiscountException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class DiscountConcurrencyIntegrationTest {

    @DynamicPropertySource
    static void registerTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> "jdbc:h2:mem:discountcr02;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database", () -> "H2");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @Autowired private OrderService orderService;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private CartRepository carts;
    @Autowired private CartItemRepository cartItems;
    @Autowired private OrderRepository orders;
    @Autowired private OrderItemRepository orderItems;
    @Autowired private NotificationRepository notifications;
    @Autowired private PaymentRepository payments;
    @Autowired private DiscountRepository discounts;
    @Autowired private DiscountRedemptionRepository redemptions;

    private User buyer1;
    private User buyer2;

    @BeforeEach
    void setUp() {
        cleanup();

        Category category = categories.save(Category.builder()
                .name("Promo " + System.nanoTime())
                .description("Concurrency fixture")
                .build());
        Product product = products.save(Product.builder()
                .name("Limited Promo Item")
                .description("Fixture")
                .mainImageUrl("fixture.png")
                .price(new BigDecimal("10.00"))
                .stockQuantity(10)
                .tags("promo")
                .category(category)
                .build());

        TestFixtures.discount(discounts, "LIMIT1", DiscountType.PERCENT,
                new BigDecimal("10"), BigDecimal.ZERO, null, 1);

        buyer1 = TestFixtures.user(users, "race1@test.com", Role.CUSTOMER);
        buyer2 = TestFixtures.user(users, "race2@test.com", Role.CUSTOMER);

        Cart cart1 = TestFixtures.cart(carts, buyer1);
        TestFixtures.cartItem(cartItems, cart1, product, 1);
        Cart cart2 = TestFixtures.cart(carts, buyer2);
        TestFixtures.cartItem(cartItems, cart2, product, 1);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        cleanup();
    }

    @Test
    void onlyOneCustomerCanTakeTheLastUsageSlot() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<Boolean> first = pool.submit(orderAttempt(buyer1, start));
            Future<Boolean> second = pool.submit(orderAttempt(buyer2, start));
            start.countDown();

            int successes = (first.get(30, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(30, TimeUnit.SECONDS) ? 1 : 0);

            assertThat(successes).isEqualTo(1);
            assertThat(discounts.findByCode("LIMIT1").orElseThrow().getRedemptionCount()).isEqualTo(1);
            assertThat(redemptions.count()).isEqualTo(1);
            assertThat(orders.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<Boolean> orderAttempt(User user, CountDownLatch start) {
        return () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            user.getEmail(), null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
            try {
                start.await();
                orderService.createOrder("LIMIT1");
                return true;
            } catch (InvalidDiscountException exhausted) {
                return false;
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private void cleanup() {
        redemptions.deleteAll();
        notifications.deleteAll();
        payments.deleteAll();
        orderItems.deleteAll();
        orders.deleteAll();
        cartItems.deleteAll();
        carts.deleteAll();
        products.deleteAll();
        categories.deleteAll();
        discounts.deleteAll();
        users.deleteAll();
    }
}
