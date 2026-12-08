package com.Reco.backend.chat.tool;

import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.model.Product;
import com.Reco.backend.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;

/** Resolves a tool reference by explicit id or by product name/tag. */
@Component
@RequiredArgsConstructor
public class ProductResolver {

    private final ProductRepository productRepository;

    public Product resolve(Map<String, Object> args) {
        Long id = ToolArgs.id(args, "productId");
        if (id != null) {
            return productRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("I could not find product #" + id));
        }

        String query = ToolArgs.text(args, "query").toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            throw new ResourceNotFoundException("Tell me which product you mean, for example by name or #id.");
        }
        return productRepository.findAll().stream()
                .filter(p -> matches(p.getName(), query)
                        || matches(p.getDescription(), query)
                        || matches(p.getTags(), query))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("I could not find a product matching \"" + query + "\"."));
    }

    private static boolean matches(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }
}
