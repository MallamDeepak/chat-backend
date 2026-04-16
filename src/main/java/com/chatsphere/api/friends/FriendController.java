package com.chatsphere.api.friends;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.chatsphere.api.auth.dto.UserDto;
import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.service.InMemoryAuthService;
import com.chatsphere.api.friends.dto.FriendNetworkEventDto;
import com.chatsphere.api.friends.dto.FriendRequestDto;
import com.chatsphere.api.friends.dto.SendFriendRequestRequest;
import com.chatsphere.api.friends.model.FriendRequest;
import com.chatsphere.api.friends.service.FriendService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private final InMemoryAuthService authService;
    private final FriendService friendService;
    private final SimpMessagingTemplate messagingTemplate;

    public FriendController(
            InMemoryAuthService authService,
            FriendService friendService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.authService = authService;
        this.friendService = friendService;
        this.messagingTemplate = messagingTemplate;
    }

    @GetMapping("/search")
    public ResponseEntity<?> searchUsers(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(name = "username") String username
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        List<UserDto> users = friendService.searchUsers(tokenUser.get().getId(), username)
                .stream()
                .map(this::toUserDto)
                .toList();

        return ResponseEntity.ok(users);
    }

    @PostMapping("/requests")
    public ResponseEntity<?> sendRequest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody SendFriendRequestRequest request
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        try {
            FriendRequest created = friendService.sendRequest(tokenUser.get().getId(), request.username());
            publishFriendEvent("REQUEST_SENT", created);
            return ResponseEntity.status(HttpStatus.CREATED).body(toRequestDto(created, true));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> friends(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        Long currentUserId = tokenUser.get().getId();
        List<UserDto> friends = friendService.acceptedConnections(currentUserId)
                .stream()
                .map(request -> request.getSender().getId().equals(currentUserId)
                        ? request.getReceiver()
                        : request.getSender())
                .map(this::toUserDto)
                .toList();

        return ResponseEntity.ok(friends);
    }

    @GetMapping("/requests")
    public ResponseEntity<?> requests(@RequestHeader(value = "Authorization", required = false) String authorization) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        Long currentUserId = tokenUser.get().getId();

        List<FriendRequestDto> incoming = friendService.incomingRequests(currentUserId)
                .stream()
                .map(request -> toRequestDto(request, false))
                .toList();

        List<FriendRequestDto> outgoing = friendService.outgoingRequests(currentUserId)
                .stream()
                .map(request -> toRequestDto(request, true))
                .toList();

        return ResponseEntity.ok(Map.of(
                "incoming", incoming,
                "outgoing", outgoing
        ));
    }

    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<?> acceptRequest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long requestId
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        try {
            FriendRequest accepted = friendService.acceptRequest(tokenUser.get().getId(), requestId);
            publishFriendEvent("REQUEST_ACCEPTED", accepted);
            return ResponseEntity.ok(toRequestDto(accepted, false));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/requests/{requestId}/reject")
    public ResponseEntity<?> rejectRequest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable Long requestId
    ) {
        Optional<AppUser> tokenUser = resolveTokenUser(authorization);
        if (tokenUser.isEmpty()) {
            return unauthorized();
        }

        try {
            FriendRequest rejected = friendService.rejectRequest(tokenUser.get().getId(), requestId);
            publishFriendEvent("REQUEST_REJECTED", rejected);
            return ResponseEntity.ok(toRequestDto(rejected, false));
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

    private UserDto toUserDto(AppUser user) {
        return new UserDto(user.getId(), user.getUsername(), user.getEmail());
    }

    private FriendRequestDto toRequestDto(FriendRequest request, boolean outgoing) {
        AppUser otherUser = outgoing ? request.getReceiver() : request.getSender();
        return new FriendRequestDto(
                request.getId(),
                toUserDto(otherUser),
                request.getStatus().name(),
                request.getCreatedAt(),
                request.getRespondedAt()
        );
    }

    private void publishFriendEvent(String type, FriendRequest request) {
        messagingTemplate.convertAndSend(
                "/topic/friends/updates",
                new FriendNetworkEventDto(
                        type,
                        request.getId(),
                        request.getSender().getId(),
                        request.getReceiver().getId()
                )
        );
    }
}
