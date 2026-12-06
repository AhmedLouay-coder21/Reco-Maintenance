package com.Reco.backend.chat.tool;

import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class SearchProductsTool implements ChatTool {

    private final ProductRepository productRepository;

    @Override
    public String name() {
        return "search_products";
    }

    @Override
    public String description() {
        return "Find products in the RECO catalogue by keyword, a maximum price, a minimum price, or an exact price.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of(
                "query", Map.of("type", "string", "description", "Keywords from the product name, tags or description"),
                "maxPrice", Map.of("type", "number", "description", "Optional maximum price"),
                "minPrice", Map.of("type", "number", "description", "Optional minimum price"),
                "exactPrice", Map.of("type", "number", "description", "Optional exact price")));
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        String query = ToolArgs.text(args, "query").toLowerCase(Locale.ROOT);
        BigDecimal maxPrice = ToolArgs.price(args, "maxPrice");
        BigDecimal minPrice = ToolArgs.price(args, "minPrice");
        BigDecimal exactPrice = ToolArgs.price(args, "exactPrice");

        List<Long> sourceIds = new ArrayList<>();
        StringBuilder details = new StringBuilder();
        int count = 0;
        for (Product product : productRepository.findAll()) {
            if (maxPrice != null && product.getPrice().compareTo(maxPrice) > 0) {
                continue;
            }
            if (minPrice != null && product.getPrice().compareTo(minPrice) < 0) {
                continue;
            }
            if (exactPrice != null && product.getPrice().compareTo(exactPrice) != 0) {
                continue;
            }
            if (!query.isEmpty() && !matches(product, query)) {
                continue;
            }

            details.append(count + 1).append(". ")
                    .append(product.getName())
                    .append(" — ")
                    .append(product.getPrice().toPlainString())
                    .append(product.getStockQuantity() > 0 ? " (in stock" : " (sold out")
                    .append(", id ").append(product.getId()).append(")\n");
            sourceIds.add(product.getId());
            count++;
            if (count == 5) {
                break;
            }
        }
        if (count == 0) {
            return ToolResult.read("I could not find any matching products in the catalogue.", List.of());
        }
        return ToolResult.read("Here is what I found:\n" + details, sourceIds);
    }

    private static boolean matches(Product product, String query) {
        return java.util.Arrays.stream(query.split("\\s+"))
                .filter(token -> token.length() > 2)
                .anyMatch(token -> contains(product.getName(), token)
                        || contains(product.getTags(), token)
                        || contains(product.getDescription(), token));
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }
}
