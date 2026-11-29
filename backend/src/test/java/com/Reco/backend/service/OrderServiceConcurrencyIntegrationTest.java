package com.Reco.backend.service;

import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.exception.InsufficientStockException;
import com.Reco.backend.exception.OrderNotEligibleException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class OrderServiceConcurrencyIntegrationTest {

    @DynamicPropertySource
    static void registerTestProperties(DynamicPropertyRegistry registry) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        registry.add("security.jwt.secret.key", () -> Base64.getEncoder().encodeToString(key));
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:ordermrr14;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database", () -> "H2");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @Autowired private OrderService orderService;
    @Autowired private UserRepository userRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PaymentRepository paymentRepository;

    private User buyer1;
    private User buyer2;
    private Product product;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        paymentRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        cartRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();

        Category category = categoryRepository.save(Category.builder()
                .name("Audio")
                .description("Audio gear")
                .build());

        product = productRepository.save(Product.builder()
                .name("Limited Synth")
                .description("Limited run")
                .mainImageUrl("https://example.com/synth.png")
                .price(new BigDecimal("100.00"))
                .stockQuantity(5)
                .tags("synth")
                .category(category)
                .build());

        buyer1 = userRepository.save(User.builder()
                .firstName("Buyer")
                .lastName("One")
                .username("buyer1")
                .email("buyer1@example.com")
                .passwordHash("hash")
                .role(Role.CUSTOMER)
                .build());

        buyer2 = userRepository.save(User.builder()
                .firstName("Buyer")
                .lastName("Two")
                .username("buyer2")
                .email("buyer2@example.com")
                .passwordHash("hash")
                .role(Role.CUSTOMER)
                .build());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void addCartItem(User user, Product p, int qty) {
        Cart cart = cartRepository.findByUser(user)
                .orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
        cartItemRepository.save(CartItem.builder().cart(cart).product(p).quantity(qty).build());
    }

    private OrderResponse createOrderAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), null)
        );
        try {
            return orderService.createOrder();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void concurrentOrdersNeverOversellLastUnitInStock() throws Exception {
        product.setStockQuantity(1);
        productRepository.save(product);

        addCartItem(buyer1, product, 1);
        addCartItem(buyer2, product, 1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> task1 = () -> {
            ready.countDown();
            start.await();
            try {
                createOrderAs(buyer1);
                return true;
            } catch (InsufficientStockException e) {
                return false;
            }
        };
        Callable<Boolean> task2 = () -> {
            ready.countDown();
            start.await();
            try {
                createOrderAs(buyer2);
                return true;
            } catch (InsufficientStockException e) {
                return false;
            }
        };

        Future<Boolean> f1 = pool.submit(task1);
        Future<Boolean> f2 = pool.submit(task2);
        ready.await();
        start.countDown();

        List<Boolean> results = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        long successes = results.stream().filter(Boolean::booleanValue).count();
        assertThat(successes).isEqualTo(1);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(0);
        assertThat(orderRepository.count()).isEqualTo(1);
    }

    @Test
    void cancellingRestoresStockOnceAndRejectsReactivation() {
        addCartItem(buyer1, product, 2);
        OrderResponse order = createOrderAs(buyer1);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(3);

        OrderResponse cancelled = orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);

        // Idempotent second cancel must not restore stock again
        orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);

        // Deleting an already-cancelled order must not restore stock again
        orderService.deleteOrder(order.getId());
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    @Test
    void cannotTransitionCancelledOrderBackToPendingOrCompleted() {
        addCartItem(buyer1, product, 2);
        OrderResponse order = createOrderAs(buyer1);
        orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);

        assertThatThrownBy(() -> orderService.updateOrderStatus(order.getId(), OrderStatus.COMPLETED))
                .isInstanceOf(OrderNotEligibleException.class);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    @Test
    void deletingPendingOrderRestoresStockOnce() {
        addCartItem(buyer1, product, 3);
        OrderResponse order = createOrderAs(buyer1);
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(2);

        orderService.deleteOrder(order.getId());

        assertThat(productRepository.findById(product.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
        assertThat(orderRepository.findById(order.getId())).isEmpty();
    }
}

