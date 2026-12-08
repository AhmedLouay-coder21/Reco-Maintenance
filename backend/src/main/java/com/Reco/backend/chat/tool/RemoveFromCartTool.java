package com.Reco.backend.chat.tool;

import com.Reco.backend.dto.response.CartResponse;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class RemoveFromCartTool implements ChatTool {

    private final CartService cartService;
    private final ProductResolver productResolver;

    @Override
    public String name() {
        return "remove_from_cart";
    }

    @Override
    public String description() {
        return "Remove a product from the signed-in customer's cart.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of(
                "productId", Map.of("type", "integer", "description", "Product id"),
                "query", Map.of("type", "string", "description", "Product name when no id is given")));
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        Product product = productResolver.resolve(args);
        CartResponse cart = cartService.removeItem(product.getId());
        return ToolResult.write(
                "Remove " + product.getName() + " from your cart",
                "Removed " + product.getName() + " from your cart.",
                "cart", cart.getCartId());
    }
}
