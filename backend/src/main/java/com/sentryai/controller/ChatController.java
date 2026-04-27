package com.sentryai.controller;

import com.sentryai.model.ChatMessage;
import com.sentryai.model.ChatSession;
import com.sentryai.service.ChatRequest;
import com.sentryai.service.ChatResponse;
import com.sentryai.service.ConversationMemoryService;
import com.sentryai.service.PromptOrchestrationService;
import com.sentryai.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

/**
 * Chat Controller — core conversation API.
 *
 * POST   /api/chat                        — synchronous chat
 * POST   /api/chat/stream                 — SSE streaming chat
 * GET    /api/chat/sessions               — list sessions for current user
 * POST   /api/chat/sessions               — create new session
 * GET    /api/chat/sessions/{id}/messages — get message history
 * DELETE /api/chat/sessions/{id}          — delete session
 */
@Slf4j
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final PromptOrchestrationService orchestrationService;
    private final ConversationMemoryService memoryService;
    private final UserRepository userRepository;

    // ─── Synchronous chat ──────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatApiRequest request,
            @AuthenticationPrincipal UserDetails principal) {

        String userId = getUserId(principal);
        String sessionId = resolveSession(request.getSessionId(), userId);

        ChatRequest chatRequest = ChatRequest.builder()
                .userMessage(request.getMessage())
                .sessionId(sessionId)
                .userId(userId)
                .providerOverride(request.getProvider())
                .temperature(request.getTemperature())
                .maxTokens(request.getMaxTokens())
                .streamingEnabled(false)
                .build();

        log.info("[Chat] user={} session={} msg='{}'",
                userId, sessionId, truncate(request.getMessage(), 80));

        ChatResponse response = orchestrationService.chat(chatRequest);
        return ResponseEntity.ok(response);
    }

    // ─── Streaming chat (SSE) ──────────────────────────────────────────────

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(
            @Valid @RequestBody ChatApiRequest request,
            @AuthenticationPrincipal UserDetails principal) {

        String userId = getUserId(principal);
        String sessionId = resolveSession(request.getSessionId(), userId);

        ChatRequest chatRequest = ChatRequest.builder()
                .userMessage(request.getMessage())
                .sessionId(sessionId)
                .userId(userId)
                .providerOverride(request.getProvider())
                .temperature(request.getTemperature())
                .maxTokens(request.getMaxTokens())
                .streamingEnabled(true)
                .build();

        log.info("[Chat/Stream] user={} session={}", userId, sessionId);
        return orchestrationService.stream(chatRequest);
    }

    // ─── Session management ────────────────────────────────────────────────

    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSession>> getSessions(
            @AuthenticationPrincipal UserDetails principal) {
        String userId = getUserId(principal);
        return ResponseEntity.ok(memoryService.getUserSessions(userId));
    }

    @PostMapping("/sessions")
    public ResponseEntity<ChatSession> createSession(
            @RequestBody(required = false) CreateSessionRequest req,
            @AuthenticationPrincipal UserDetails principal) {
        String userId = getUserId(principal);
        String title = (req != null && req.getTitle() != null) ? req.getTitle() : "New Chat";
        ChatSession session = memoryService.createSession(userId, title);
        return ResponseEntity.ok(session);
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<List<ChatMessage>> getMessages(
            @PathVariable String sessionId,
            @AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(memoryService.getSessionHistory(sessionId));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable String sessionId,
            @AuthenticationPrincipal UserDetails principal) {
        memoryService.deleteSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/sessions/{sessionId}/title")
    public ResponseEntity<Void> renameSession(
            @PathVariable String sessionId,
            @RequestBody RenameRequest req,
            @AuthenticationPrincipal UserDetails principal) {
        memoryService.updateSessionTitle(sessionId, req.getTitle());
        return ResponseEntity.ok().build();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────

    private String getUserId(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found: " + principal.getUsername()))
                .getId().toString();
    }

    private String resolveSession(String sessionId, String userId) {
        if (sessionId != null && !sessionId.isBlank()) return sessionId;
        return memoryService.createSession(userId, "New Chat").getId().toString();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    // ─── DTOs ─────────────────────────────────────────────────────────────

    @Data
    public static class ChatApiRequest {
        @NotBlank private String message;
        private String sessionId;
        private String provider;    // optional: OPENAI | AZURE_OPENAI | OLLAMA
        private Double temperature;
        private Integer maxTokens;
    }

    @Data
    public static class CreateSessionRequest {
        private String title;
    }

    @Data
    public static class RenameRequest {
        @NotBlank private String title;
    }
}
