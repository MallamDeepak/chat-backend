package com.chatsphere.api.friends.dto;

import java.time.Instant;

import com.chatsphere.api.auth.dto.UserDto;

public record FriendRequestDto(
        Long id,
        UserDto user,
        String status,
        Instant createdAt,
        Instant respondedAt
) {
}
