package com.scaleurl.web;

import java.util.List;

public record ApiError(int status, String message, List<FieldViolation> fieldErrors) {

    public ApiError {
        fieldErrors = List.copyOf(fieldErrors);
    }

    public record FieldViolation(String field, String message) {
    }
}
