package com.anike.contactcenter.routing.api;

import com.anike.contactcenter.routing.service.ChatService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chats")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateChatRequest request) {
        return chatService.create(callerId(jwt), request);
    }

    @GetMapping("/waiting")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public List<ChatResponse> waiting() {
        return chatService.waiting();
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('AGENT')")
    public List<ChatResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return chatService.mine(callerId(jwt));
    }

    @GetMapping("/{id}")
    public ChatResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return chatService.get(id, callerId(jwt), isSupervisor(jwt));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('AGENT')")
    public ChatResponse accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return chatService.accept(callerId(jwt), id);
    }

    @PostMapping("/{id}/close")
    public ChatResponse close(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return chatService.close(callerId(jwt), isSupervisor(jwt), id);
    }

    private static UUID callerId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    private static boolean isSupervisor(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("SUPERVISOR");
    }
}
