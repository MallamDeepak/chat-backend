package com.chatsphere.api.auth.dto;

public record AuthResponse(
        String token,
        UserDto user
) {
}
