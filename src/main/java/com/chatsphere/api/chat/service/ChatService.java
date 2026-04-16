package com.chatsphere.api.chat.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.repository.AppUserRepository;
import com.chatsphere.api.chat.model.ChatMessage;
import com.chatsphere.api.chat.repository.ChatMessageRepository;
import com.chatsphere.api.friends.service.FriendService;

@Service
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final AppUserRepository appUserRepository;
    private final FriendService friendService;

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            AppUserRepository appUserRepository,
            FriendService friendService
    ) {
        this.chatMessageRepository = chatMessageRepository;
        this.appUserRepository = appUserRepository;
        this.friendService = friendService;
    }

    @Transactional
    public ChatMessage sendMessage(Long senderId, Long receiverId, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Message text is required");
        }

        AppUser sender = appUserRepository.findById(senderId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid sender"));
        AppUser receiver = appUserRepository.findById(receiverId)
                .orElseThrow(() -> new IllegalArgumentException("Recipient not found"));

        if (senderId.equals(receiverId)) {
            throw new IllegalArgumentException("You cannot message yourself");
        }
        if (!friendService.areFriends(senderId, receiverId)) {
            throw new IllegalArgumentException("You can only message accepted friends");
        }

        ChatMessage message = new ChatMessage(sender, receiver, text);
        return chatMessageRepository.save(message);
    }

    @Transactional(readOnly = true)
    public List<ChatMessage> getConversation(Long currentUserId, Long otherUserId) {
        if (currentUserId.equals(otherUserId)) {
            throw new IllegalArgumentException("Invalid conversation user");
        }
        if (!friendService.areFriends(currentUserId, otherUserId)) {
            throw new IllegalArgumentException("Conversation is available for accepted friends only");
        }

        return chatMessageRepository.findBySenderIdAndReceiverIdOrSenderIdAndReceiverIdOrderByCreatedAtAsc(
                currentUserId,
                otherUserId,
                otherUserId,
                currentUserId
        );
    }
}