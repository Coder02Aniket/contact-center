package com.anike.contactcenter.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "email is required")
        @Email(message = "must be a valid email address")
        @Size(max = 320, message = "must be at most 320 characters")
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 12, max = 72, message = "must be between 12 and 72 characters")
        String password,

        @Size(max = 80, message = "must be at most 80 characters")
        String displayName) {
}
