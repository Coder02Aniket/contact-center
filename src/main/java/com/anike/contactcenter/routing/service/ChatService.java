package com.anike.contactcenter.routing.service;

import com.anike.contactcenter.routing.api.ChatResponse;
import com.anike.contactcenter.routing.api.CreateChatRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Orchestrates the steps that must not share a transaction: persist a chat, then assign
 * in separate transactions, then read the result. Keeping it non-transactional is
 * deliberate — it is what guarantees an assignment failure cannot roll back a chat the
 * customer already created.
 */
@Service
public class ChatService {

    private final ChatDataService dataService;
    private final AssignmentDispatcher dispatcher;

    public ChatService(ChatDataService dataService, AssignmentDispatcher dispatcher) {
        this.dataService = dataService;
        this.dispatcher = dispatcher;
    }

    public ChatResponse create(UUID customerId, CreateChatRequest request) {
        UUID chatId = dataService.createWaiting(customerId, request);
        dispatcher.drainWaiting();
        return dataService.get(chatId, customerId, false);
    }

    public ChatResponse accept(UUID callerId, UUID chatId) {
        return dataService.accept(callerId, chatId);
    }

    public ChatResponse close(UUID callerId, boolean supervisor, UUID chatId) {
        ChatResponse closed = dataService.close(callerId, supervisor, chatId);
        dispatcher.drainWaiting();
        return closed;
    }

    public ChatResponse get(UUID chatId, UUID callerId, boolean supervisor) {
        return dataService.get(chatId, callerId, supervisor);
    }

    public List<ChatResponse> waiting() {
        return dataService.waiting();
    }

    public List<ChatResponse> mine(UUID callerId) {
        return dataService.mine(callerId);
    }
}
