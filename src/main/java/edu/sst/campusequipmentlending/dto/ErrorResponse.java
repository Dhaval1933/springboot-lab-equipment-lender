package edu.sst.campusequipmentlending.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record ErrorResponse(
        int status,
        String message,
        String path,
        Map<String, String> errors
) {
    public ErrorResponse {
        if (errors == null || errors.isEmpty()) {
            errors = Map.of();
        } else {
            errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
        }
    }
}
