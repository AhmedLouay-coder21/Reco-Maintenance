package com.Reco.backend.controller;

import com.Reco.backend.dto.request.DiscountCreateRequest;
import com.Reco.backend.dto.request.DiscountUpdateRequest;
import com.Reco.backend.dto.request.DiscountValidationRequest;
import com.Reco.backend.dto.response.CartResponse;
import com.Reco.backend.dto.response.DiscountResponse;
import com.Reco.backend.dto.response.DiscountValidationResponse;
import com.Reco.backend.service.CartService;
import com.Reco.backend.service.DiscountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Discount", description = "Discount code preview and administration")
@RestController
@RequestMapping("/api/v1/discounts")
@RequiredArgsConstructor
public class DiscountController {

    private final DiscountService discountService;
    private final CartService cartService;

    @Operation(summary = "Preview a discount code against the current cart")
    @PostMapping("/validate")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<DiscountValidationResponse> validate(
            @Valid @RequestBody DiscountValidationRequest request) {
        CartResponse cart = cartService.getCart();
        return ResponseEntity.ok(discountService.validate(request.getCode(), cart.getSubtotal()));
    }

    @Operation(summary = "Create a discount code")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DiscountResponse> create(@Valid @RequestBody DiscountCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(discountService.create(request));
    }

    @Operation(summary = "List discount codes with their redemption counts")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<DiscountResponse>> list() {
        return ResponseEntity.ok(discountService.list());
    }

    @Operation(summary = "Update a discount code's limits, window or active flag")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DiscountResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody DiscountUpdateRequest request) {
        return ResponseEntity.ok(discountService.update(id, request));
    }
}
