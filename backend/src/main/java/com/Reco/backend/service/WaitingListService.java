package com.Reco.backend.service;

import com.Reco.backend.dto.response.WaitingListEntryResponse;
import com.Reco.backend.exception.ResourceNotFoundException;
import com.Reco.backend.exception.WaitingListException;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.model.WaitingListEntry;
import com.Reco.backend.model.WaitingListStatus;
import com.Reco.backend.repository.ProductRepository;
import com.Reco.backend.repository.UserRepository;
import com.Reco.backend.repository.WaitingListRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * MR-21 backend: customers join a waiting list for an out-of-stock product
 * and receive one in-app notification when the product is back in stock.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class WaitingListService {

    private final WaitingListRepository waitingListRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public WaitingListEntryResponse join(Long productId) {
        User user = getCurrentUser();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (product.getStockQuantity() > 0) {
            throw new WaitingListException("Product is in stock; no waiting list is needed");
        }
        if (waitingListRepository.findByUserAndProduct(user, product).isPresent()) {
            throw new WaitingListException("You are already on the waiting list for this product");
        }

        WaitingListEntry entry = waitingListRepository.save(WaitingListEntry.builder()
                .user(user)
                .product(product)
                .status(WaitingListStatus.WAITING)
                .build());
        return toResponse(entry);
    }

    public void leave(Long productId) {
        User user = getCurrentUser();
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        WaitingListEntry entry = waitingListRepository.findByUserAndProduct(user, product)
                .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found"));
        waitingListRepository.delete(entry);
    }

    @Transactional(readOnly = true)
    public List<WaitingListEntryResponse> getMyEntries() {
        return waitingListRepository.findByUserOrderByCreatedAtDesc(getCurrentUser())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countByProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return waitingListRepository.countByProduct(product);
    }

    /**
     * Notify WAITING customers in join order when an admin raises stock from
     * zero, or when stock is returned by a cancelled/deleted unpaid order.
     * Repeated stock edits never produce a second notice because entries are
     * moved to NOTIFIED as they are notified.
     */
    public void notifyWaitingCustomers(Product product, int previousStock) {
        if (previousStock > 0 || product.getStockQuantity() <= 0) {
            return;
        }

        List<WaitingListEntry> entries = waitingListRepository
                .findByProductAndStatusOrderByCreatedAtAscIdAsc(product, WaitingListStatus.WAITING);
        Instant now = Instant.now();
        for (WaitingListEntry entry : entries) {
            User user = entry.getUser();
            if (user.getDeletedAt() != null) {
                // A deleted account must not receive a notification.
                waitingListRepository.delete(entry);
                continue;
            }
            notificationService.notifyWaitingList(user, product);
            entry.setStatus(WaitingListStatus.NOTIFIED);
            entry.setNotifiedAt(now);
            waitingListRepository.save(entry);
        }
    }

    public void deleteEntriesForProduct(Product product) {
        waitingListRepository.deleteByProduct(product);
    }

    public void deleteEntriesForUser(User user) {
        waitingListRepository.deleteByUser(user);
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private WaitingListEntryResponse toResponse(WaitingListEntry entry) {
        return new WaitingListEntryResponse(
                entry.getId(),
                entry.getUser().getId(),
                entry.getProduct().getId(),
                entry.getProduct().getName(),
                entry.getStatus(),
                entry.getCreatedAt(),
                entry.getNotifiedAt()
        );
    }
}
