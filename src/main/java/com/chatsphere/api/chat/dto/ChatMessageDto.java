package com.chatsphere.api.chat.dto;

import java.time.Instant;

public record ChatMessageDto(
        Long id,
        Long senderId,
        Long receiverId,
        String text,
        Instant createdAt
) {
}