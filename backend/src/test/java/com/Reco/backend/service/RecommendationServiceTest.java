package com.Reco.backend.service;

import com.Reco.backend.dto.request.InteractionRequest;
import com.Reco.backend.model.*;
import com.Reco.backend.recommendation.RecommendationStrategyFactory;
import com.Reco.backend.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserInteractionRepository userInteractionRepository;
    @Mock private ProductSimilarityRepository productSimilarityRepository;
    @Mock private RecommendationCacheRepository recommendationCacheRepository;
    @Mock private ReviewRepository reviewRepository;
    @Mock private RecommendationStrategyFactory strategyFactory;
    @Mock private OrderItemRepository orderItemRepository;

    @InjectMocks
    private RecommendationService recommendationService;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void trackInteractionIgnoresExternalCartAddToPreventDuplicateOrFailedIncrements() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("buyer@example.com", null)
        );

        User user = User.builder().id(1L).email("buyer@example.com").build();
        Product product = Product.builder()
                .id(7L)
                .name("Resonator")
                .totalClicks(0)
                .totalCartAdds(2)
                .popularityScore(BigDecimal.ZERO)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        InteractionRequest req = new InteractionRequest();
        req.setProductId(7L);
        req.setInteractionType("CART_ADD");

        recommendationService.trackInteraction(1L, req);

        assertThat(product.getTotalCartAdds()).isEqualTo(2);
        verify(userInteractionRepository, never()).save(any());
        verify(productRepository, never()).save(any());
    }

    @Test
    void recordCartAddInteractionIncrementsTotalCartAddsByOneAndUpdatesPopularity() {
        User user = User.builder().id(1L).email("buyer@example.com").build();
        Product product = Product.builder()
                .id(7L)
                .name("Resonator")
                .totalClicks(0)
                .totalCartAdds(2)
                .popularityScore(BigDecimal.ZERO)
                .build();

        when(reviewRepository.avgRatingByProduct(product)).thenReturn(Optional.of(0.0));

        recommendationService.recordCartAddInteraction(user, product);

        assertThat(product.getTotalCartAdds()).isEqualTo(3);
        assertThat(product.getPopularityScore()).isGreaterThan(BigDecimal.ZERO);
        verify(userInteractionRepository).save(any(UserInteraction.class));
        verify(productRepository).save(product);
        verify(recommendationCacheRepository).deleteByUser(user);
    }

    @Test
    void trackClickInteractionStillIncrementsClicksAndUpdatesPopularity() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("buyer@example.com", null)
        );

        User user = User.builder().id(1L).email("buyer@example.com").build();
        Product product = Product.builder()
                .id(7L)
                .name("Resonator")
                .totalClicks(0)
                .totalCartAdds(0)
                .popularityScore(BigDecimal.ZERO)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));
        when(reviewRepository.avgRatingByProduct(product)).thenReturn(Optional.of(0.0));

        InteractionRequest req = new InteractionRequest();
        req.setProductId(7L);
        req.setInteractionType("CLICK");

        recommendationService.trackInteraction(1L, req);

        assertThat(product.getTotalClicks()).isEqualTo(1);
        assertThat(product.getPopularityScore()).isGreaterThan(BigDecimal.ZERO);
        verify(userInteractionRepository).save(any(UserInteraction.class));
        verify(productRepository).save(product);
        verify(recommendationCacheRepository).deleteByUser(user);
    }
}
