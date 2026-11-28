package com.Reco.backend.service;

import com.Reco.backend.dto.request.CartItemAddRequest;
import com.Reco.backend.dto.request.CartItemUpdateRequest;
import com.Reco.backend.exception.InsufficientStockException;
import com.Reco.backend.model.*;
import com.Reco.backend.repository.*;
import com.Reco.backend.support.TestFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CartStockTest {

    @Autowired private CartService cartService;
    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private CartRepository carts;
    @Autowired private CartItemRepository cartItems;

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void addingMoreThanAvailableStockIsAnInsufficientStockError() {
        User user = TestFixtures.user(users, "stock@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 2);
        TestFixtures.cart(carts, user);
        TestFixtures.authenticate(user);

        assertThatThrownBy(() -> cartService.addItem(new CartItemAddRequest(product.getId(), 3)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Not enough stock");
    }

    @Test
    void updatingToMoreThanAvailableStockIsAnInsufficientStockError() {
        User user = TestFixtures.user(users, "stock2@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 5);
        Cart cart = TestFixtures.cart(carts, user);
        TestFixtures.cartItem(cartItems, cart, product, 1);
        TestFixtures.authenticate(user);

        assertThatThrownBy(() -> cartService.updateItem(product.getId(), new CartItemUpdateRequest(6)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Not enough stock");
    }

    @Test
    void addingAnOutOfStockProductIsAnInsufficientStockError() {
        User user = TestFixtures.user(users, "stock3@test.com", Role.CUSTOMER);
        Product product = TestFixtures.product(products, TestFixtures.category(categories), 0);
        TestFixtures.cart(carts, user);
        TestFixtures.authenticate(user);

        assertThatThrownBy(() -> cartService.addItem(new CartItemAddRequest(product.getId(), 1)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessage("Out of stock");
    }
}