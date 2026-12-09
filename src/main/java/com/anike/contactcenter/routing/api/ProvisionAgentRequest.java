package com.anike.contactcenter.routing.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Supervisor-only. The password is the one being set for the new agent account;
 * it is never echoed back.
 */
public record ProvisionAgentRequest(
        @NotBlank(message = "email is required")
        @Email(message = "must be a valid email address")
        @Size(max = 320, message = "must be at most 320 characters")
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 12, max = 72, message = "must be between 12 and 72 characters")
        String password,

        @Size(max = 80, message = "must be at most 80 characters")
        String displayName,

        @Min(value = 1, message = "must be at least 1")
        @Max(value = 50, message = "must be at most 50")
        int capacity,

        @NotEmpty(message = "at least one skill is required")
        @Size(max = 20, message = "must contain at most 20 skills")
        List<@NotBlank(message = "skill name must not be blank") @Size(max = 60, message = "must be at most 60 characters") String> skills) {
}
