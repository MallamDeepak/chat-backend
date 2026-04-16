package com.chatsphere.api.auth.dto;

public record UserDto(
        Long id,
        String username,
        String email
) {
}
