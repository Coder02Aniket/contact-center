package com.anike.contactcenter.routing.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * priority is optional; when absent the chat is treated as priority 3. requiredSkill is
 * optional; when absent any available agent may take the chat.
 */
public record CreateChatRequest(
        @Size(max = 60, message = "must be at most 60 characters")
        String requiredSkill,

        @Min(value = 1, message = "must be at least 1")
        @Max(value = 5, message = "must be at most 5")
        Integer priority) {
}
