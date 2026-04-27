package com.sentryai.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Individual chat message entity.
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "chat_messages", indexes = {
        @Index(name = "idx_messages_session_id", columnList = "session_id"),
        @Index(name = "idx_messages_created_at", columnList = "created_at")
})
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** JSON array of tool calls made during this response */
    @Column(columnDefinition = "TEXT")
    private String toolCallsJson;

    /** JSON array of RAG source references */
    @Column(columnDefinition = "TEXT")
    private String ragSourcesJson;

    /** Token count for usage tracking */
    private Integer tokenCount;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public enum Role {
        SYSTEM, USER, ASSISTANT
    }
}
