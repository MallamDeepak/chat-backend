package com.chatsphere.api.friends.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.chatsphere.api.friends.model.FriendRequest;
import com.chatsphere.api.friends.model.FriendRequestStatus;

public interface FriendRequestRepository extends JpaRepository<FriendRequest, Long> {

    @EntityGraph(attributePaths = { "sender", "receiver" })
    List<FriendRequest> findByReceiverIdAndStatusOrderByCreatedAtDesc(Long receiverId, FriendRequestStatus status);

    @EntityGraph(attributePaths = { "sender", "receiver" })
    List<FriendRequest> findBySenderIdAndStatusOrderByCreatedAtDesc(Long senderId, FriendRequestStatus status);

    @EntityGraph(attributePaths = { "sender", "receiver" })
    List<FriendRequest> findByStatusAndSenderIdOrStatusAndReceiverIdOrderByRespondedAtDescCreatedAtDesc(
            FriendRequestStatus senderStatus,
            Long senderId,
            FriendRequestStatus receiverStatus,
            Long receiverId
    );

        @Query("""
                        select count(fr) > 0
                        from FriendRequest fr
                        where fr.status = :status
                            and (
                                (fr.sender.id = :firstUserId and fr.receiver.id = :secondUserId)
                                or
                                (fr.sender.id = :secondUserId and fr.receiver.id = :firstUserId)
                            )
                        """)
        boolean existsAcceptedConnectionBetween(Long firstUserId, Long secondUserId, FriendRequestStatus status);

    Optional<FriendRequest> findBySenderIdAndReceiverId(Long senderId, Long receiverId);
}
