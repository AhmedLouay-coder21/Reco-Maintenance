package com.Reco.backend;

import com.Reco.backend.dto.request.ProductRequest;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MR-21 / TC-15 to TC-24: waiting-list API, stock notifications and cleanup.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.flyway.enabled=false"
})
@Transactional
class WaitingListTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private WaitingListRepository waitingListRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private ProductService productService;

    private User alice;
    private User bob;
    private Product product;
    private Category category;

    @BeforeEach
    void setUp() {
        category = categoryRepository.save(Category.builder()
                .name("waitlist-category-" + UUID.randomUUID())
                .build());
        alice = saveUser("alice-wl", "alice-wl@example.com", Role.CUSTOMER);
        bob = saveUser("bob-wl", "bob-wl@example.com", Role.CUSTOMER);
        saveUser("admin-wl", "admin-wl@example.com", Role.ADMIN);
        product = saveProduct("Sold out " + UUID.randomUUID(), 0);
    }

    @Test
    void guestCannotJoin() throws Exception {
        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isUnauthorized());
        assertThat(waitingListRepository.countByProduct(product)).isZero();
    }

    @Test
    @WithMockUser(username = "alice-wl@example.com", roles = "CUSTOMER")
    void customerJoinsOnceAndGetsWaitingStatus() throws Exception {
        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.productId").value(product.getId()));

        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"));

        assertThat(waitingListRepository.countByProduct(product)).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "alice-wl@example.com", roles = "CUSTOMER")
    void cannotJoinAProductThatIsInStock() throws Exception {
        product.setStockQuantity(3);
        productRepository.save(product);

        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isBadRequest());
        assertThat(waitingListRepository.countByProduct(product)).isZero();
    }

    @Test
    @WithMockUser(username = "alice-wl@example.com", roles = "CUSTOMER")
    void leavingRemovesEntryAndSecondDeleteIsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isNotFound());
        assertThat(waitingListRepository.countByProduct(product)).isZero();
    }

    @Test
    @WithMockUser(username = "alice-wl@example.com", roles = "CUSTOMER")
    void listContainsOnlyTheCallersEntries() throws Exception {
        mockMvc.perform(post("/api/v1/waitlist/products/{productId}", product.getId()))
                .andExpect(status().isCreated());
        joinAs(bob, product);

        mockMvc.perform(get("/api/v1/waitlist/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(alice.getId()));
    }

    @Test
    void onlyAdminCanReadWaitingCount() throws Exception {
        joinAs(alice, product);
        joinAs(bob, product);

        mockMvc.perform(get("/api/v1/waitlist/products/{productId}/count", product.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/waitlist/products/{productId}/count", product.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("admin-wl@example.com").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void stockIncreaseNotifiesEveryWaitingCustomerOnceInJoinOrder() {
        joinAs(alice, product);
        joinAs(bob, product);

        updateStock(product, 5);

        List<WaitingListEntry> entries = waitingListRepository.findAll();
        assertThat(entries).hasSize(2);
        assertThat(entries).allSatisfy(entry -> {
            assertThat(entry.getStatus()).isEqualTo(WaitingListStatus.NOTIFIED);
            assertThat(entry.getNotifiedAt()).isNotNull();
        });

        List<Notification> notices = waitlistNotifications();
        assertThat(notices).hasSize(2);
        assertThat(notices).allSatisfy(n -> assertThat(n.getMessage()).contains(product.getName()));
        assertThat(notices.stream().map(n -> n.getUser().getId()).toList())
                .containsExactly(alice.getId(), bob.getId());
    }

    @Test
    void laterStockEditsDoNotSendMoreNotices() {
        joinAs(alice, product);
        updateStock(product, 5);
        updateStock(product, 8);
        updateStock(product, 3);

        assertThat(waitlistNotifications()).hasSize(1);
        assertThat(waitingListRepository.findAll())
                .allSatisfy(entry -> assertThat(entry.getStatus()).isEqualTo(WaitingListStatus.NOTIFIED));
    }

    @Test
    void deletingAnEntryAfterNotificationStillLeavesTheNotification() throws Exception {
        joinAs(alice, product);
        updateStock(product, 2);

        mockMvc.perform(delete("/api/v1/waitlist/products/{productId}", product.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user("alice-wl@example.com").roles("CUSTOMER")))
                .andExpect(status().isNoContent());

        assertThat(waitingListRepository.countByProduct(product)).isZero();
        assertThat(waitlistNotifications()).hasSize(1);
    }

    @Test
    void deletingProductRemovesItsWaitingListEntries() {
        joinAs(alice, product);
        joinAs(bob, product);

        productService.deleteProduct(product.getId());

        assertThat(waitingListRepository.findAll()).isEmpty();
    }

    @Test
    void deletedCustomerIsNotNotified() throws Exception {
        joinAs(alice, product);
        alice.setDeletedAt(java.time.Instant.now());
        userRepository.save(alice);

        updateStock(product, 4);

        assertThat(waitlistNotifications()).isEmpty();
        assertThat(waitingListRepository.findAll()).isEmpty();
    }

    private void joinAs(User user, Product target) {
        waitingListRepository.save(WaitingListEntry.builder()
                .user(user)
                .product(target)
                .status(WaitingListStatus.WAITING)
                .build());
    }

    private void updateStock(Product target, int stock) {
        productService.updateProduct(ProductRequest.builder()
                .categoryId(target.getCategory().getId())
                .name(target.getName())
                .description(target.getDescription())
                .mainImageUrl(target.getMainImageUrl())
                .price(target.getPrice())
                .stockQuantity(stock)
                .tags(target.getTags())
                .build(), target.getId());
    }

    private List<Notification> waitlistNotifications() {
        return notificationRepository.findAll().stream()
                .filter(n -> n.getType() == NotificationType.WAITLIST)
                .filter(n -> n.getMessage().contains(product.getName()))
                .sorted(Comparator.comparing(Notification::getId))
                .toList();
    }

    private User saveUser(String username, String email, Role role) {
        return userRepository.save(User.builder()
                .firstName(username)
                .lastName("Test")
                .username(username)
                .email(email)
                .passwordHash("$2a$10$notarealhashnotarealhashnotarealhashnotarealhash")
                .role(role)
                .build());
    }

    private Product saveProduct(String name, int stock) {
        return productRepository.save(Product.builder()
                .name(name)
                .category(category)
                .description("test")
                .mainImageUrl("https://example.com/image.png")
                .price(BigDecimal.TEN)
                .stockQuantity(stock)
                .tags("")
                .build());
    }
}
