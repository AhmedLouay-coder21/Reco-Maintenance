package com.Reco.backend.chat.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageRequest {

    private Long sessionId;

    @NotBlank(message = "Message must not be blank")
    @Size(max = 1000, message = "Message must be at most 1000 characters")
    private String message;
}
