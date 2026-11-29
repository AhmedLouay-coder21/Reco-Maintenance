package com.Reco.backend.service;

import com.Reco.backend.dto.request.CartItemAddRequest;
import com.Reco.backend.exception.InsufficientStockException;
import com.Reco.backend.model.Cart;
import com.Reco.backend.model.CartItem;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.repository.CartItemRepository;
import com.Reco.backend.repository.CartRepository;
import com.Reco.backend.repository.ProductRepository;
import com.Reco.backend.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private RecommendationService recommendationService;

    @InjectMocks
    private CartService cartService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void addItemRecordsCartAddInteractionOnceAfterSaveSucceeds() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("buyer@example.com", null)
        );
        User user = User.builder().id(1L).email("buyer@example.com").build();
        Cart cart = Cart.builder().id(10L).user(user).build();
        Product product = Product.builder()
                .id(5L)
                .name("Signal Lamp")
                .price(new BigDecimal("49.99"))
                .stockQuantity(10)
                .totalCartAdds(3)
                .build();

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(user));
        when(cartRepository.findByUser(user)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.empty());
        when(cartItemRepository.findByCart(cart)).thenReturn(List.of(
                CartItem.builder().cart(cart).product(product).quantity(2).build()
        ));

        CartItemAddRequest request = new CartItemAddRequest();
        request.setProductId(5L);
        request.setQuantity(2);

        cartService.addItem(request);

        verify(cartItemRepository).save(any(CartItem.class));
        verify(recommendationService, times(1)).recordCartAddInteraction(user, product);
        verify(productRepository, never()).save(any());
        assertThat(product.getTotalCartAdds()).isEqualTo(3);
    }

    @Test
    void failedAddItemDoesNotRecordCartAddInteraction() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("buyer@example.com", null)
        );
        User user = User.builder().id(1L).email("buyer@example.com").build();
        Cart cart = Cart.builder().id(10L).user(user).build();
        Product product = Product.builder()
                .id(5L)
                .name("Empty Synth")
                .price(new BigDecimal("49.99"))
                .stockQuantity(0)
                .totalCartAdds(3)
                .build();

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(user));
        when(cartRepository.findByUser(user)).thenReturn(Optional.of(cart));
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.empty());

        CartItemAddRequest request = new CartItemAddRequest();
        request.setProductId(5L);
        request.setQuantity(1);

        // MR-18: out-of-stock cart errors are 400 InsufficientStockException.
        assertThatThrownBy(() -> cartService.addItem(request))
                .isInstanceOf(InsufficientStockException.class);

        verify(cartItemRepository, never()).save(any());
        verify(recommendationService, never()).recordCartAddInteraction(any(), any());
    }
}
