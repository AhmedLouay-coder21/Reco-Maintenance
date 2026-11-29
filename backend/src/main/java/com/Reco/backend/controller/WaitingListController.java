package com.Reco.backend.controller;

import com.Reco.backend.dto.response.WaitingListEntryResponse;
import com.Reco.backend.service.WaitingListService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "WaitingList", description = "Waiting list for out-of-stock products (MR-21)")
@RestController
@RequestMapping("/api/v1/waitlist")
public class WaitingListController {

    private final WaitingListService waitingListService;

    public WaitingListController(WaitingListService waitingListService) {
        this.waitingListService = waitingListService;
    }

    @Operation(summary = "Join the waiting list for an out-of-stock product")
    @PostMapping("/products/{productId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<WaitingListEntryResponse> join(@PathVariable Long productId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(waitingListService.join(productId));
    }

    @Operation(summary = "Leave a waiting list")
    @DeleteMapping("/products/{productId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> leave(@PathVariable Long productId) {
        waitingListService.leave(productId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List the signed-in customer's waiting-list entries")
    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<List<WaitingListEntryResponse>> getMyEntries() {
        return ResponseEntity.ok(waitingListService.getMyEntries());
    }

    @Operation(summary = "Get the number of waiting customers for a product (admin only)")
    @GetMapping("/products/{productId}/count")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Long>> countByProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(Map.of("count", waitingListService.countByProduct(productId)));
    }
}
