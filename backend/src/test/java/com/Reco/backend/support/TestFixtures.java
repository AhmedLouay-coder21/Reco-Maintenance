package com.Reco.backend.support;

import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;

/** Shared fixture builders for service tests running on the H2 test profile. */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static User user(UserRepository users, String email, Role role) {
        return users.save(User.builder()
                .firstName("Test")
                .lastName("User")
                .username(email.split("@")[0])
                .email(email)
                .passwordHash("encoded")
                .role(role)
                .build());
    }

    public static Category category(CategoryRepository categories) {
        return categories.save(Category.builder()
                .name("Test category " + System.nanoTime())
                .description("Fixture")
                .build());
    }

    public static Product product(ProductRepository products, Category category, int stock) {
        return product(products, category, stock, new BigDecimal("10.00"));
    }

    public static Product product(ProductRepository products, Category category, int stock, BigDecimal price) {
        return products.save(Product.builder()
                .name("Test product " + System.nanoTime())
                .description("Fixture")
                .mainImageUrl("fixture.png")
                .price(price)
                .stockQuantity(stock)
                .tags("fixture")
                .category(category)
                .build());
    }

    public static Discount discount(DiscountRepository discounts, String code, DiscountType type,
                                    BigDecimal value, BigDecimal minSubtotal,
                                    BigDecimal maxDiscountAmount, Integer usageLimit) {
        return discounts.save(Discount.builder()
                .code(code)
                .type(type)
                .value(value)
                .minSubtotal(minSubtotal)
                .maxDiscountAmount(maxDiscountAmount)
                .usageLimit(usageLimit)
                .active(true)
                .build());
    }

    public static Cart cart(CartRepository carts, User user) {
        return carts.save(Cart.builder().user(user).build());
    }

    public static void cartItem(CartItemRepository items, Cart cart, Product product, int quantity) {
        items.save(CartItem.builder()
                .cart(cart)
                .product(product)
                .quantity(quantity)
                .build());
    }

    public static void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        user.getEmail(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
    }
}