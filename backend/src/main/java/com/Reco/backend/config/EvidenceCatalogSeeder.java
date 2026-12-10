package com.Reco.backend.config;

import com.Reco.backend.model.Category;
import com.Reco.backend.model.Product;
import com.Reco.backend.repository.CategoryRepository;
import com.Reco.backend.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Supplies a small catalogue for the in-memory evidence profile. Production
 * and normal development databases keep their own product data unchanged.
 */
@Component
@Profile("evidence")
@RequiredArgsConstructor
public class EvidenceCatalogSeeder implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    public void run(String... args) {
        if (productRepository.count() > 0) {
            return;
        }

        Category electronics = categoryRepository.save(Category.builder()
                .name("Electronics")
                .description("Evidence catalogue electronics")
                .build());
        Category home = categoryRepository.save(Category.builder()
                .name("Home & Office")
                .description("Evidence catalogue home and office products")
                .build());

        productRepository.saveAll(List.of(
                product("Wireless Mouse", "Ergonomic wireless mouse with quiet clicks.", "mouse.png",
                        "29.99", 18, "electronics,mouse,wireless", electronics),
                product("Mechanical Keyboard", "Compact mechanical keyboard with backlit keys.", "keyboard.png",
                        "89.99", 12, "electronics,keyboard,mechanical", electronics),
                product("USB-C Hub", "Seven-port USB-C hub for laptops and tablets.", "hub.png",
                        "49.99", 9, "electronics,usb-c,accessories", electronics),
                product("Desk Lamp", "Adjustable LED desk lamp with warm and cool light modes.", "lamp.png",
                        "39.99", 15, "home,office,lighting", home),
                product("Premium Office Chair", "Supportive ergonomic chair for long work sessions.", "chair.png",
                        "129.99", 4, "home,office,chair,ergonomic", home)
        ));
    }

    private static Product product(String name, String description, String imageUrl,
                                   String price, int stock, String tags, Category category) {
        return Product.builder()
                .name(name)
                .description(description)
                .mainImageUrl(imageUrl)
                .price(new BigDecimal(price))
                .stockQuantity(stock)
                .tags(tags)
                .category(category)
                .build();
    }
}
