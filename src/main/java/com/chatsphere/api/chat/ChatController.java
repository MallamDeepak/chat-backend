package com.chatsphere.api.chat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.service.InMemoryAuthService;
import com.chatsphere.api.chat.dto.ChatMessageDto;
import com.chatsphere.api.chat.dto.SendMessageRequest;
import com.chatsphere.api.chat.model.ChatMessage;
import com.chatsphere.api.chat.service.ChatService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final InMemoryAuthService authService;
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(
            InMemoryAuthService authService,
            ChatService chatService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.authService = authService;
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/messages")
    public ResponseEntity<?> conversation(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(name = "userId") Long userId
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        try {
            List<ChatMessageDto> messages = chatService
                    .getConversation(tokenUser.get().getId(), userId)
                    .stream()
                    .map(this::toDto)
                    .toList();
            return ResponseEntity.ok(messages);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/messages")
    public ResponseEntity<?> send(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody SendMessageRequest request
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        try {
            ChatMessage created = chatService.sendMessage(tokenUser.get().getId(), request.receiverId(), request.text());
            ChatMessageDto payload = toDto(created);

            messagingTemplate.convertAndSend("/topic/chat/" + created.getSender().getId(), payload);
            messagingTemplate.convertAndSend("/topic/chat/" + created.getReceiver().getId(), payload);

            return ResponseEntity.status(HttpStatus.CREATED).body(payload);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private Optional<AppUser> resolveTokenUser(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer demo-token-")) {
            return Optional.empty();
        }
        String identifier = authorization.replace("Bearer demo-token-", "").trim();
        return authService.findByIdentifier(identifier);
    }

    private ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Missing or invalid token"));
    }

    private ChatMessageDto toDto(ChatMessage message) {
        return new ChatMessageDto(
                message.getId(),
                message.getSender().getId(),
                message.getReceiver().getId(),
                message.getContent(),
                message.getCreatedAt()
        );
    }
}