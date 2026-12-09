package com.anike.contactcenter.common.error;

public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("The refresh token is missing, expired or no longer valid");
    }

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
