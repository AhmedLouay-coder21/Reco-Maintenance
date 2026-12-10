package com.Reco.backend.service;

import com.Reco.backend.dto.response.OrderItemResponse;
import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.exception.CartEmptyException;
import com.Reco.backend.exception.InsufficientStockException;
import com.Reco.backend.exception.OrderCancellationNotEligibleException;
import com.Reco.backend.exception.OrderNotEligibleException;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final NotificationRepository notificationRepository;
    private final CartService cartService;
    private final NotificationService notificationService;
    private final WaitingListService waitingListService;
    private final DiscountService discountService;

    @Value("${app.orders.cancel-after-minutes:30}")
    private long cancelAfterMinutes;

    @PersistenceContext
    private EntityManager entityManager;


    public OrderResponse createOrder() {
        return createOrder(null);
    }

    public OrderResponse createOrder(String discountCode) {
        User user = getCurrentUser();
        Cart cart = cartService.getOrCreateCart(user);
        List<CartItem> cartItems = cartItemRepository.findByCart(cart);

        if (cartItems.isEmpty()) {
            throw new CartEmptyException("Cart is empty");
        }

        BigDecimal subtotal = cartItems.stream()
                .map(this::cartLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);

        // CR-02: validate the code before any stock is touched so a bad code is a clean 400.
        DiscountService.AppliedDiscount applied = (discountCode == null || discountCode.isBlank())
                ? null
                : discountService.applyToOrder(discountCode, subtotal, user);
        BigDecimal discountAmount = applied == null
                ? BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP)
                : applied.amount();
        BigDecimal totalAmount = subtotal.subtract(discountAmount).setScale(2, java.math.RoundingMode.HALF_UP);

        // Lock and deduct in deterministic product ID order to prevent overselling and deadlocks
        List<CartItem> sortedItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        for (CartItem item : sortedItems) {
            if (item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Invalid cart item quantity");
            }
            Product product = item.getProduct();
            int updated = productRepository.decrementStock(product.getId(), item.getQuantity());
            if (updated == 0) {
                throw new InsufficientStockException(
                        "Insufficient stock for product: " + product.getName()
                );
            }
        }

        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PENDING)
                .subtotal(subtotal)
                .discountAmount(discountAmount)
                .discountCode(applied == null ? null : applied.code())
                .totalAmount(totalAmount)
                .build();

        Order savedOrder = orderRepository.save(order);

        // The discount row is locked and its redemption recorded inside this transaction.
        if (applied != null) {
            BigDecimal redeemed = discountService.redeem(applied.code(), subtotal, user, savedOrder);
            if (redeemed.compareTo(discountAmount) != 0) {
                savedOrder.setDiscountAmount(redeemed);
                savedOrder.setTotalAmount(subtotal.subtract(redeemed)
                        .setScale(2, java.math.RoundingMode.HALF_UP));
                orderRepository.save(savedOrder);
            }
        }

        List<OrderItem> orderItems = cartItems.stream()
                .map(item -> OrderItem.builder()
                        .order(savedOrder)
                        .product(item.getProduct())
                        .quantity(item.getQuantity())
                        .priceAtPurchase(item.getProduct().getPrice())
                        .build())
                .collect(Collectors.toList());

        orderItemRepository.saveAll(orderItems);
        // MR-13: the cart stays until payment succeeds, so a failed payment can be retried.

        notificationService.notifyOrderStatusChange(savedOrder, OrderStatus.PENDING);

        return toResponse(savedOrder, orderItems);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        verifyOrderOwnership(order);
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUser() {
        return getOrdersByUser(null);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUser(OrderStatus status) {
        User user = getCurrentUser();
        List<Order> orders = (status == null)
                ? orderRepository.findAllByUser(user)
                : orderRepository.findByUserAndStatus(user, status);

        return orders.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private void verifyOrderOwnership(Order order) {
        User user = getCurrentUser();
        if (!order.getUser().getId().equals(user.getId()) && !user.getRole().equals(Role.ADMIN)) {
            throw new ResourceNotFoundException("Order not found");
        }
    }

    public OrderResponse updateOrderStatus(Long orderId, OrderStatus status) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        OrderStatus previousStatus = order.getStatus();
        if (previousStatus == status) {
            return toResponse(order);
        }
        if (previousStatus == OrderStatus.CANCELLED) {
            throw new OrderNotEligibleException("Cancelled order cannot change status");
        }
        if (status == OrderStatus.CANCELLED) {
            return applyCancellation(order, CancellationReason.ADMIN);
        }
        order.setStatus(status);
        Order updated = orderRepository.save(order);
        notificationService.notifyOrderStatusChange(updated, status);

        return toResponse(updated);
    }

    /** Customer-only cancellation path: owned pending orders may be cancelled once. */
    public OrderResponse cancelOrder(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        verifyOrderOwnership(order);
        return applyCancellation(order, CancellationReason.CUSTOMER);
    }

    @Transactional(readOnly = true)
    public List<OrderItemResponse> getOrderItems(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        verifyOrderOwnership(order);

        return orderItemRepository.findByOrder(order)
                .stream()
                .map(this::toItemResponse)
                .collect(Collectors.toList());
    }

    public void deleteOrder(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (order.getStatus() != OrderStatus.CANCELLED) {
            restoreOrderStock(order);
        }
        discountService.releaseRedemption(order);
        notificationRepository.detachOrder(order);
        paymentRepository.findByOrder(order).ifPresent(paymentRepository::delete);
        List<OrderItem> items = orderItemRepository.findByOrder(order);
        orderItemRepository.deleteAll(items);
        orderRepository.delete(order);
    }

    /**
     * MR-14: return stock atomically in deterministic product-id order.
     * MR-21: after each return, notify waiting customers if stock went 0 -> positive.
     */
    private void restoreOrderStock(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrder(order).stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();
        for (OrderItem item : items) {
            Product product = item.getProduct();
            int previousStock = product.getStockQuantity();
            productRepository.incrementStock(product.getId(), item.getQuantity());
            entityManager.refresh(product);
            waitingListService.notifyWaitingCustomers(product, previousStock);
        }
    }

    /** Shared, locked and idempotent cancellation transition for every cancellation path. */
    private OrderResponse applyCancellation(Order order, CancellationReason reason) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return toResponse(order);
        }
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new OrderCancellationNotEligibleException("Completed orders cannot be cancelled. Please contact support for a refund.");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new OrderCancellationNotEligibleException("Only pending orders can be cancelled.");
        }

        restoreOrderStock(order);
        // CR-02: an unpaid order's coupon becomes reusable when it is cancelled.
        discountService.releaseRedemption(order);
        order.setStatus(OrderStatus.CANCELLED);
        Order updated = orderRepository.save(order);
        notificationService.notifyOrderStatusChange(updated, OrderStatus.CANCELLED, reason);
        return toResponse(updated);
    }

    private BigDecimal cartLineTotal(CartItem item) {
        return item.getProduct().getPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrder(order);
        return toResponse(order, items);
    }

    private OrderResponse toResponse(Order order, List<OrderItem> items) {
        List<OrderItemResponse> itemResponses = items.stream()
                .map(this::toItemResponse)
                .collect(Collectors.toList());

        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getSubtotal() != null ? order.getSubtotal() : order.getTotalAmount(),
                order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO,
                order.getDiscountCode(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                itemResponses
        );
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        Product product = item.getProduct();
        BigDecimal lineTotal = item.getPriceAtPurchase()
                .multiply(BigDecimal.valueOf(item.getQuantity()));

        return new OrderItemResponse(
                product.getId(),
                product.getName(),
                item.getQuantity(),
                item.getPriceAtPurchase(),
                lineTotal
        );
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void cancelExpiredOrders() {
        List<Order> pending = orderRepository.findByStatusAndCreatedAtBefore(
                OrderStatus.PENDING, Instant.now().minus(cancelAfterMinutes, ChronoUnit.MINUTES));

        for (Order order : pending) {
            orderRepository.findByIdForUpdate(order.getId())
                    .ifPresent(lockedOrder -> applyCancellation(lockedOrder, CancellationReason.PAYMENT_TIMEOUT));
        }
    }
}
