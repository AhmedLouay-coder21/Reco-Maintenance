package com.Reco.backend;

import com.Reco.backend.chat.model.*;
import com.Reco.backend.chat.repository.ChatActionRepository;
import com.Reco.backend.chat.repository.ChatMessageRepository;
import com.Reco.backend.chat.repository.ChatSessionRepository;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CR-03: chat answers are grounded, and a tool never changes state until the
 * customer confirms the pending action.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.flyway.enabled=false",
        "app.chat.provider=mock"
})
class ChatAssistantTest {

    @Autowired
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CartRepository cartRepository;
    @Autowired
    private CartItemRepository cartItemRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private ChatSessionRepository chatSessionRepository;
    @Autowired
    private ChatActionRepository chatActionRepository;
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    @Autowired
    private NotificationRepository notificationRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private OrderItemRepository orderItemRepository;
    @Autowired
    private UserInteractionRepository userInteractionRepository;
    @Autowired
    private ProductSimilarityRepository productSimilarityRepository;
    @Autowired
    private RecommendationCacheRepository recommendationCacheRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private WaitingListRepository waitingListRepository;

    private User alice;
    private User bob;
    private Product mouse;
    private Product keyboard;

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder()
                .name("chat-category-" + UUID.randomUUID())
                .build());
        String suffix = UUID.randomUUID().toString();
        alice = userRepository.save(User.builder()
                .firstName("Alice").lastName("Chat").username("alice-chat")
                .email("alice-chat-" + suffix + "@example.com").passwordHash("encoded")
                .role(Role.CUSTOMER).build());
        bob = userRepository.save(User.builder()
                .firstName("Bob").lastName("Chat").username("bob-chat")
                .email("bob-chat-" + suffix + "@example.com").passwordHash("encoded")
                .role(Role.CUSTOMER).build());
        mouse = productRepository.save(Product.builder()
                .name("Wireless Mouse").description("Ergonomic wireless mouse")
                .mainImageUrl("mouse.png").price(new BigDecimal("10.00"))
                .stockQuantity(5).tags("electronics,mouse").category(category).build());
        keyboard = productRepository.save(Product.builder()
                .name("Premium Keyboard").description("Mechanical keyboard")
                .mainImageUrl("keyboard.png").price(new BigDecimal("120.00"))
                .stockQuantity(3).tags("electronics,keyboard").category(category).build());
    }

    @AfterEach
    void cleanUp() {
        chatActionRepository.deleteAll();
        chatMessageRepository.deleteAll();
        chatSessionRepository.deleteAll();
        notificationRepository.deleteAll();
        paymentRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        cartRepository.deleteAll();
        userInteractionRepository.deleteAll();
        productSimilarityRepository.deleteAll();
        recommendationCacheRepository.deleteAll();
        reviewRepository.deleteAll();
        waitingListRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void guestCannotChat() throws Exception {
        mockMvc.perform(post("/api/v1/chat/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void readOnlySearchIsGroundedInTheCatalogue() throws Exception {
        JsonNode reply = json(send(alice, "show Wireless Mouse"));
        assertThat(reply.get("reply").asText()).contains("Wireless Mouse");
        assertThat(reply.get("sources")).hasSize(1);
        assertThat(reply.get("sources").get(0).get("name").asText()).isEqualTo("Wireless Mouse");
        assertThat(reply.get("pendingAction").isNull()).isTrue();
    }

    @Test
    void priceOnlySearchesDoNotBecomeProductNameQueries() throws Exception {
        assertThat(json(send(alice, "find something under 50")).get("reply").asText())
                .contains(mouse.getName()).doesNotContain(keyboard.getName());
        assertThat(json(send(alice, "find something above 110")).get("reply").asText())
                .contains(keyboard.getName()).doesNotContain(mouse.getName());
        assertThat(json(send(alice, "find something with 120")).get("reply").asText())
                .contains(keyboard.getName()).doesNotContain(mouse.getName());
    }

    @Test
    void addToCartRequiresConfirmationAndIsIdempotent() throws Exception {
        JsonNode proposed = json(send(alice, "add 2 of Wireless Mouse to cart"));
        JsonNode action = proposed.get("pendingAction");
        assertThat(action).isNotNull();
        assertThat(action.get("status").asText()).isEqualTo("PENDING_CONFIRMATION");
        assertThat(action.get("summary").asText()).contains("Add 2");
        assertThat(cartItemRepository.count()).isZero();

        long actionId = action.get("id").asLong();
        String key = action.get("idempotencyKey").asText();
        JsonNode executed = json(postJson("/api/v1/chat/actions/" + actionId + "/confirm", alice,
                Map.of("idempotencyKey", key)));
        assertThat(executed.get("status").asText()).isEqualTo("EXECUTED");
        assertThat(cartItemRepository.count()).isEqualTo(1);
        assertThat(cartItemRepository.findAll().get(0).getQuantity()).isEqualTo(2);

        JsonNode replay = json(postJson("/api/v1/chat/actions/" + actionId + "/confirm", alice,
                Map.of("idempotencyKey", key)));
        assertThat(replay.get("status").asText()).isEqualTo("EXECUTED");
        assertThat(cartItemRepository.findAll().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void discardingAnActionPreventsExecution() throws Exception {
        JsonNode action = json(send(alice, "add 1 of Wireless Mouse to cart")).get("pendingAction");
        long actionId = action.get("id").asLong();
        String key = action.get("idempotencyKey").asText();

        mockMvc.perform(delete("/api/v1/chat/actions/" + actionId).with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isNoContent());
        JsonNode afterCancel = json(postJson("/api/v1/chat/actions/" + actionId + "/confirm", alice,
                Map.of("idempotencyKey", key)));
        assertThat(afterCancel.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(cartItemRepository.count()).isZero();
    }

    @Test
    void anotherCustomerCannotReadASessionOrConfirmAnAction() throws Exception {
        ChatSession session = chatSessionRepository.save(ChatSession.builder()
                .user(alice).contextJson("{}").updatedAt(Instant.now()).build());

        mockMvc.perform(get("/api/v1/chat/sessions/" + session.getId() + "/messages")
                        .with(user(bob.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isNotFound());

        ChatAction action = chatActionRepository.save(ChatAction.builder()
                .session(session).user(alice).tool("create_order").argumentsJson("{}")
                .summary("Place an order").status(ChatActionStatus.PENDING_CONFIRMATION)
                .idempotencyKey(UUID.randomUUID().toString())
                .expiresAt(Instant.now().plusSeconds(300)).build());

        mockMvc.perform(post("/api/v1/chat/actions/" + action.getId() + "/confirm")
                        .with(user(bob.getEmail()).roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idempotencyKey\":\"" + action.getIdempotencyKey() + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancellingAnOrderThroughChatRestoresStock() throws Exception {
        Cart cart = cartRepository.save(Cart.builder().user(alice).build());
        cartItemRepository.save(CartItem.builder().cart(cart).product(mouse).quantity(1).build());

        MvcResult placed = mockMvc.perform(post("/api/v1/orders")
                        .with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isCreated()).andReturn();
        long orderId = objectMapper.readTree(placed.getResponse().getContentAsString()).get("id").asLong();
        assertThat(productRepository.findById(mouse.getId()).orElseThrow().getStockQuantity()).isEqualTo(4);

        JsonNode action = json(send(alice, "cancel order " + orderId)).get("pendingAction");
        assertThat(action).isNotNull();
        JsonNode executed = json(postJson("/api/v1/chat/actions/" + action.get("id").asLong() + "/confirm",
                alice, Map.of("idempotencyKey", action.get("idempotencyKey").asText())));
        assertThat(executed.get("status").asText()).isEqualTo("EXECUTED");
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productRepository.findById(mouse.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
    }

    @Test
    void customerCanCancelOwnPendingOrderOnceThroughOrderEndpoint() throws Exception {
        Cart cart = cartRepository.save(Cart.builder().user(alice).build());
        cartItemRepository.save(CartItem.builder().cart(cart).product(mouse).quantity(2).build());

        MvcResult placed = mockMvc.perform(post("/api/v1/orders")
                        .with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isCreated()).andReturn();
        long orderId = objectMapper.readTree(placed.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/cancel")
                        .with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/cancel")
                        .with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isOk());

        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productRepository.findById(mouse.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);
        assertThat(notificationRepository.findAll().stream()
                .filter(notification -> notification.getOrder() != null
                        && notification.getOrder().getId().equals(orderId))
                .filter(notification -> notification.getMessage().contains("at your request")))
                .hasSize(1);
    }

    @Test
    void customerCannotCancelCompletedOrder() throws Exception {
        Order completed = orderRepository.save(Order.builder()
                .user(alice).status(OrderStatus.COMPLETED).totalAmount(new BigDecimal("10.00")).build());

        mockMvc.perform(post("/api/v1/orders/" + completed.getId() + "/cancel")
                        .with(user(alice.getEmail()).roles("CUSTOMER")))
                .andExpect(status().isConflict());
    }

    private String send(User user, String message) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/chat/messages")
                        .with(user(user.getEmail()).roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("message", message))))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    private String postJson(String path, User user, Object body) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .with(user(user.getEmail()).roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    private JsonNode json(String body) throws Exception {
        return objectMapper.readTree(body);
    }
}
