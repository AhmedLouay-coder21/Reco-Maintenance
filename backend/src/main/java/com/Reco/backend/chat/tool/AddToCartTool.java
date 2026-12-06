package com.Reco.backend.chat.tool;

import com.Reco.backend.dto.request.CartItemAddRequest;
import com.Reco.backend.dto.response.CartResponse;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class AddToCartTool implements ChatTool {

    private final CartService cartService;
    private final ProductResolver productResolver;

    @Override
    public String name() {
        return "add_to_cart";
    }

    @Override
    public String description() {
        return "Add a product to the signed-in customer's cart. Quantity must be between 1 and 10.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of(
                "productId", Map.of("type", "integer", "description", "Product id, for example 5 or #5"),
                "query", Map.of("type", "string", "description", "Product name when no id is given"),
                "quantity", Map.of("type", "integer", "description", "Number of units (1-10)")));
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        Product product = productResolver.resolve(args);
        int quantity = ToolArgs.quantity(args);
        CartResponse cart = cartService.addItem(new CartItemAddRequest(product.getId(), quantity));
        return ToolResult.write(
                "Add " + quantity + " × " + product.getName() + " to your cart",
                "Done — " + quantity + " × " + product.getName() + " is in your cart. "
                        + "Your cart now holds " + cart.getTotalQuantity() + " item(s).",
                "cart", cart.getCartId());
    }
}
