package com.chatsphere.api.friends.dto;

public record FriendNetworkEventDto(
        String type,
        Long requestId,
        Long actorUserId,
        Long targetUserId
) {
}
