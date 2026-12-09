package com.anike.contactcenter.chat.websocket;

import com.anike.contactcenter.chat.api.MessageResponse;
import com.anike.contactcenter.chat.api.SendMessageRequest;
import com.anike.contactcenter.chat.service.ChatMessagingService;
import com.anike.contactcenter.common.error.ConflictException;
import com.anike.contactcenter.common.error.NotFoundException;
import com.anike.contactcenter.common.websocket.StompErrorResponder;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

@Controller
public class ChatMessagingController {

    private final ChatMessagingService messagingService;
    private final SimpMessagingTemplate messagingTemplate;
    private final StompErrorResponder errorResponder;

    public ChatMessagingController(
            ChatMessagingService messagingService,
            SimpMessagingTemplate messagingTemplate,
            StompErrorResponder errorResponder) {
        this.messagingService = messagingService;
        this.messagingTemplate = messagingTemplate;
        this.errorResponder = errorResponder;
    }

    @MessageMapping("/chat.send")
    public void send(@Valid @Payload SendMessageRequest request, Principal principal) {
        Authentication authentication = (Authentication) principal;
        MessageResponse message = messagingService.send(
                StompSubscriptionAuthorizer.userId(authentication),
                StompSubscriptionAuthorizer.isSupervisor(authentication),
                request);
        messagingTemplate.convertAndSend("/topic/chat/" + request.chatId(), message);
    }

    @MessageExceptionHandler(AccessDeniedException.class)
    public void handleForbidden(
            AccessDeniedException exception, Principal principal, @Header("simpDestination") String destination) {
        errorResponder.send(principal, "FORBIDDEN", "You are not allowed to send to this chat", destination);
    }

    @MessageExceptionHandler(NotFoundException.class)
    public void handleMissing(
            NotFoundException exception, Principal principal, @Header("simpDestination") String destination) {
        errorResponder.send(principal, "NOT_FOUND", exception.getMessage(), destination);
    }

    @MessageExceptionHandler(ConflictException.class)
    public void handleConflict(
            ConflictException exception, Principal principal, @Header("simpDestination") String destination) {
        errorResponder.send(principal, "CONFLICT", exception.getMessage(), destination);
    }

    @MessageExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    public void handleInvalid(
            Exception exception, Principal principal, @Header("simpDestination") String destination) {
        errorResponder.send(
                principal, "VALIDATION_FAILED", "The message is invalid", destination);
    }

    @MessageExceptionHandler(MessageConversionException.class)
    public void handleUnreadable(
            MessageConversionException exception, Principal principal, @Header("simpDestination") String destination) {
        errorResponder.send(principal, "MALFORMED_REQUEST", "The message could not be parsed", destination);
    }
}
