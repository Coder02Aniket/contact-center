package com.anike.contactcenter.common.websocket;

import java.security.Principal;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class StompErrorResponder {

    private final SimpMessagingTemplate messagingTemplate;

    public StompErrorResponder(@Lazy SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void send(Principal principal, String code, String message, String destination) {
        if (principal == null) {
            return;
        }
        messagingTemplate.convertAndSendToUser(
                principal.getName(), "/queue/errors", StompError.of(code, message, destination));
    }
}
