package com.sentryai.service;

import com.sentryai.model.ChatMessage;
import com.sentryai.model.ChatSession;
import com.sentryai.llm.LlmMessage;
import com.sentryai.repository.ChatMessageRepository;
import com.sentryai.repository.ChatSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages conversation memory with a sliding window strategy.
 * Persists messages in PostgreSQL and assembles the context window
 * for each LLM call.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationMemoryService {

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;

    @Value("${sentryai.memory.max-messages:20}")
    private int maxMessages;

    /**
     * Get or create a session.
     */
    @Transactional
    public ChatSession getOrCreateSession(String sessionId, String userId) {
        return sessionRepository.findById(UUID.fromString(sessionId))
                .orElseGet(() -> {
                    ChatSession session = new ChatSession();
                    session.setId(UUID.fromString(sessionId));
                    session.setUserId(UUID.fromString(userId));
                    session.setTitle("New Chat");
                    return sessionRepository.save(session);
                });
    }

    /**
     * Create a new session.
     */
    @Transactional
    public ChatSession createSession(String userId, String title) {
        ChatSession session = new ChatSession();
        session.setUserId(UUID.fromString(userId));
        session.setTitle(title != null ? title : "New Chat");
        return sessionRepository.save(session);
    }

    /**
     * Save a user message.
     */
    @Transactional
    public ChatMessage saveUserMessage(String sessionId, String content) {
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(UUID.fromString(sessionId));
        msg.setRole(ChatMessage.Role.USER);
        msg.setContent(content);
        return messageRepository.save(msg);
    }

    /**
     * Save an assistant message.
     */
    @Transactional
    public ChatMessage saveAssistantMessage(String sessionId, String content, String toolCallsJson) {
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(UUID.fromString(sessionId));
        msg.setRole(ChatMessage.Role.ASSISTANT);
        msg.setContent(content);
        msg.setToolCallsJson(toolCallsJson);
        return messageRepository.save(msg);
    }

    /**
     * Retrieve the sliding window of messages for LLM context.
     * Returns at most maxMessages most recent messages.
     */
    public List<LlmMessage> getContextWindow(String sessionId) {
        List<ChatMessage> messages = messageRepository
                .findBySessionIdOrderByCreatedAtAsc(UUID.fromString(sessionId));

        // Apply sliding window
        if (messages.size() > maxMessages) {
            messages = messages.subList(messages.size() - maxMessages, messages.size());
        }

        return messages.stream()
                .map(msg -> switch (msg.getRole()) {
                    case USER -> LlmMessage.user(msg.getContent());
                    case ASSISTANT -> LlmMessage.assistant(msg.getContent());
                    case SYSTEM -> LlmMessage.system(msg.getContent());
                })
                .toList();
    }

    /**
     * Retrieve full message history for display in UI.
     */
    public List<ChatMessage> getSessionHistory(String sessionId) {
        return messageRepository.findBySessionIdOrderByCreatedAtAsc(UUID.fromString(sessionId));
    }

    /**
     * Get all sessions for a user.
     */
    public List<ChatSession> getUserSessions(String userId) {
        return sessionRepository.findByUserIdOrderByUpdatedAtDesc(UUID.fromString(userId));
    }

    /**
     * Update session title (auto-generated from first message).
     */
    @Transactional
    public void updateSessionTitle(String sessionId, String title) {
        sessionRepository.findById(UUID.fromString(sessionId)).ifPresent(session -> {
            session.setTitle(title.length() > 60 ? title.substring(0, 60) + "..." : title);
            sessionRepository.save(session);
        });
    }

    /**
     * Delete session and all its messages.
     */
    @Transactional
    public void deleteSession(String sessionId) {
        messageRepository.deleteBySessionId(UUID.fromString(sessionId));
        sessionRepository.deleteById(UUID.fromString(sessionId));
    }
}
