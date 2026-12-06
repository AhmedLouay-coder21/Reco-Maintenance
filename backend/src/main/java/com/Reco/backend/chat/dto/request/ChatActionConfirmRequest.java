package com.Reco.backend.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatActionConfirmRequest {

    @NotBlank(message = "idempotencyKey is required")
    @Size(max = 64)
    private String idempotencyKey;
}
