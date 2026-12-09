package com.anike.contactcenter.chat.repository;

import com.anike.contactcenter.chat.domain.Message;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /**
     * The id tiebreak makes the order total when two messages share a timestamp, so a
     * transcript never shuffles between two reads.
     */
    List<Message> findByChatIdOrderByCreatedAtAscIdAsc(UUID chatId);
}
