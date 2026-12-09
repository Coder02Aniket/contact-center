package com.anike.contactcenter.presence;

import com.anike.contactcenter.common.websocket.StompErrorResponder;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Controller;

/**
 * Explicit presence changes from the agent console. Connecting already means AVAILABLE;
 * this frame is how an agent goes BUSY or takes themselves OFFLINE without closing the
 * tab.
 */
@Controller
public class PresenceMessagingController {

    private static final String AGENT_ROLE = "ROLE_AGENT";

    private final PresenceService presenceService;
    private final StompErrorResponder errorResponder;

    public PresenceMessagingController(PresenceService presenceService, StompErrorResponder errorResponder) {
        this.presenceService = presenceService;
        this.errorResponder = errorResponder;
    }

    @MessageMapping("/presence")
    public void changeStatus(@Valid @Payload PresenceStatusRequest request, Principal principal) {
        Authentication authentication = (Authentication) principal;
        if (!hasAgentRole(authentication)) {
            errorResponder.send(principal, "FORBIDDEN", "Only agents have a presence state", "/app/presence");
            return;
        }
        presenceService.changeStatus(UUID.fromString(authentication.getName()), request.status());
    }

    @MessageExceptionHandler({MethodArgumentNotValidException.class, MessageConversionException.class})
    public void handleInvalidPayload(
            Exception exception,
            Principal principal,
            @Header("simpDestination") String destination) {
        errorResponder.send(principal, "VALIDATION_FAILED", "Unknown presence status", destination);
    }

    private static boolean hasAgentRole(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(AGENT_ROLE::equals);
    }
}
