package com.anike.contactcenter.chat.api;

import com.anike.contactcenter.chat.domain.Message;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SendMessageRequest(
        @NotNull UUID chatId,
        @NotBlank @Size(max = Message.MAX_BODY_LENGTH) String body) {
}
