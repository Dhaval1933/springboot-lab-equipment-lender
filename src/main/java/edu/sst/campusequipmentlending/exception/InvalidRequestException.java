package edu.sst.campusequipmentlending.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class InvalidRequestException extends RuntimeException {

    private final Map<String, String> errors;

    public InvalidRequestException(String message) {
        this(message, Map.of());
    }

    public InvalidRequestException(String message, Map<String, String> errors) {
        super(message);
        if (errors == null || errors.isEmpty()) {
            this.errors = Map.of();
        } else {
            this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
        }
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
