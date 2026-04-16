package com.chatsphere.api.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotNull(message = "receiverId is required")
        Long receiverId,

        @NotBlank(message = "text is required")
        @Size(max = 2000, message = "text must be at most 2000 characters")
        String text
) {
}