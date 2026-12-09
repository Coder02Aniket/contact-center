package com.anike.contactcenter.common.error;

/**
 * Raised for both an unknown email and a wrong password, with an identical message,
 * so the response does not reveal which accounts exist.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
