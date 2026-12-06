package com.Reco.backend.chat.tool;

import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.model.User;
import com.Reco.backend.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GetMyOrdersTool implements ChatTool {

    private final OrderService orderService;

    @Override
    public String name() {
        return "get_my_orders";
    }

    @Override
    public String description() {
        return "List the signed-in customer's own orders with id, status and amount.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of());
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        List<OrderResponse> orders = orderService.getOrdersByUser();
        if (orders.isEmpty()) {
            return ToolResult.read("You have no orders yet.", List.of());
        }
        StringBuilder details = new StringBuilder("Your orders:\n");
        orders.stream().limit(5).forEach(order -> details.append("#")
                .append(order.getId()).append(" — ")
                .append(order.getStatus()).append(" — ")
                .append(order.getTotalAmount().toPlainString()).append("\n"));
        return ToolResult.read(details.toString(), List.of());
    }
}
