package com.Reco.backend.chat.tool;

import com.Reco.backend.dto.response.OrderResponse;
import com.Reco.backend.model.User;
import com.Reco.backend.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class CreateOrderTool implements ChatTool {

    private final OrderService orderService;

    @Override
    public String name() {
        return "create_order";
    }

    @Override
    public String description() {
        return "Create a pending order from the signed-in customer's cart. Payment is done separately on the payment page.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of());
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        OrderResponse order = orderService.createOrder();
        return ToolResult.write(
                "Place order from your cart (total " + order.getTotalAmount().toPlainString() + ")",
                "Order #" + order.getId() + " was created with total "
                        + order.getTotalAmount().toPlainString()
                        + ". Continue on the payment page to pay for it.",
                "order", order.getId());
    }
}
