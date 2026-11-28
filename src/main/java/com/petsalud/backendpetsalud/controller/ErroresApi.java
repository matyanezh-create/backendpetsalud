package com.petsalud.backendpetsalud.controller;

import java.time.format.DateTimeParseException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class ErroresApi {
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> validacion(IllegalArgumentException error) {
        return Map.of("mensaje", error.getMessage());
    }

    @ExceptionHandler(DateTimeParseException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> fechaInvalida() {
        return Map.of("mensaje", "La fecha debe estar en formato ISO 8601");
    }
}
