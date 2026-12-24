package com.netconfighub.common;

public class InvalidConfigurationException extends RuntimeException {
    public InvalidConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }

    public InvalidConfigurationException(String message) {
        super(message);
    }
}
