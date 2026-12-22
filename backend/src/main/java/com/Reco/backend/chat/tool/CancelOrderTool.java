package com.Reco.backend.chat.tool;

import com.Reco.backend.model.OrderStatus;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.OrderRepository;
import com.Reco.backend.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class CancelOrderTool implements ChatTool {

    private final OrderService orderService;
    private final OrderRepository orderRepository;

    @Override
    public String name() {
        return "cancel_order";
    }

    @Override
    public String description() {
        return "Cancel the signed-in customer's own pending order and return its stock.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of(
                "orderId", Map.of("type", "integer", "description", "Order id; omit to cancel the newest pending order")));
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        Long orderId = ToolArgs.id(args, "orderId");
        if (orderId == null) {
            orderId = orderRepository
                    .findFirstByUserAndStatusOrderByCreatedAtDescIdDesc(user, OrderStatus.PENDING)
                    .orElseThrow(() -> new ResourceNotFoundException("You have no pending order to cancel."))
                    .getId();
        }
        orderService.cancelOrder(orderId);
        return ToolResult.write(
                "Cancel order #" + orderId + " and return its stock",
                "Order #" + orderId + " was cancelled and its stock was returned.",
                "order", orderId);
    }
}