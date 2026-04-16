package com.chatsphere.api.friends.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chatsphere.api.auth.model.AppUser;
import com.chatsphere.api.auth.repository.AppUserRepository;
import com.chatsphere.api.friends.model.FriendRequest;
import com.chatsphere.api.friends.model.FriendRequestStatus;
import com.chatsphere.api.friends.repository.FriendRequestRepository;

@Service
public class FriendService {

    private final AppUserRepository appUserRepository;
    private final FriendRequestRepository friendRequestRepository;

    public FriendService(AppUserRepository appUserRepository, FriendRequestRepository friendRequestRepository) {
        this.appUserRepository = appUserRepository;
        this.friendRequestRepository = friendRequestRepository;
    }

    public List<AppUser> searchUsers(Long currentUserId, String usernameQuery) {
        String query = usernameQuery == null ? "" : usernameQuery.trim();
        if (query.isEmpty()) {
            return List.of();
        }
        return appUserRepository.findTop20ByUsernameContainingIgnoreCaseAndIdNotOrderByUsernameAsc(query, currentUserId);
    }

    @Transactional
    public FriendRequest sendRequest(Long senderId, String receiverUsername) {
        AppUser sender = appUserRepository.findById(senderId)
                .orElseThrow(() -> new IllegalArgumentException("Invalid sender"));

        AppUser receiver = appUserRepository.findByUsernameIgnoreCase(receiverUsername.trim())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (sender.getId().equals(receiver.getId())) {
            throw new IllegalArgumentException("You cannot send a friend request to yourself");
        }

        FriendRequest sameDirection = friendRequestRepository
                .findBySenderIdAndReceiverId(sender.getId(), receiver.getId())
                .orElse(null);

        if (sameDirection != null) {
            if (sameDirection.getStatus() == FriendRequestStatus.PENDING) {
                throw new IllegalArgumentException("Friend request already sent");
            }
            if (sameDirection.getStatus() == FriendRequestStatus.ACCEPTED) {
                throw new IllegalArgumentException("You are already friends");
            }
            sameDirection.markPending();
            return friendRequestRepository.save(sameDirection);
        }

        FriendRequest reverseDirection = friendRequestRepository
                .findBySenderIdAndReceiverId(receiver.getId(), sender.getId())
                .orElse(null);

        if (reverseDirection != null) {
            if (reverseDirection.getStatus() == FriendRequestStatus.PENDING) {
                throw new IllegalArgumentException("This user already sent you a request. Accept it in pending requests.");
            }
            if (reverseDirection.getStatus() == FriendRequestStatus.ACCEPTED) {
                throw new IllegalArgumentException("You are already friends");
            }
        }

        FriendRequest created = new FriendRequest(sender, receiver, FriendRequestStatus.PENDING);
        return friendRequestRepository.save(created);
    }

    public List<FriendRequest> incomingRequests(Long currentUserId) {
        return friendRequestRepository.findByReceiverIdAndStatusOrderByCreatedAtDesc(currentUserId, FriendRequestStatus.PENDING);
    }

    public List<FriendRequest> outgoingRequests(Long currentUserId) {
        return friendRequestRepository.findBySenderIdAndStatusOrderByCreatedAtDesc(currentUserId, FriendRequestStatus.PENDING);
    }

    public List<FriendRequest> acceptedConnections(Long currentUserId) {
        return friendRequestRepository.findByStatusAndSenderIdOrStatusAndReceiverIdOrderByRespondedAtDescCreatedAtDesc(
                FriendRequestStatus.ACCEPTED,
                currentUserId,
                FriendRequestStatus.ACCEPTED,
                currentUserId
        );
    }

    public boolean areFriends(Long firstUserId, Long secondUserId) {
        if (firstUserId.equals(secondUserId)) {
            return false;
        }
        return friendRequestRepository.existsAcceptedConnectionBetween(firstUserId, secondUserId, FriendRequestStatus.ACCEPTED);
    }

    @Transactional
    public FriendRequest acceptRequest(Long currentUserId, Long requestId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Friend request not found"));

        if (!request.getReceiver().getId().equals(currentUserId)) {
            throw new IllegalArgumentException("You can only accept requests sent to you");
        }
        if (request.getStatus() != FriendRequestStatus.PENDING) {
            throw new IllegalArgumentException("Only pending requests can be accepted");
        }

        request.markAccepted();
        return friendRequestRepository.save(request);
    }

    @Transactional
    public FriendRequest rejectRequest(Long currentUserId, Long requestId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Friend request not found"));

        if (!request.getReceiver().getId().equals(currentUserId)) {
            throw new IllegalArgumentException("You can only reject requests sent to you");
        }
        if (request.getStatus() != FriendRequestStatus.PENDING) {
            throw new IllegalArgumentException("Only pending requests can be rejected");
        }

        request.markRejected();
        return friendRequestRepository.save(request);
    }
}
