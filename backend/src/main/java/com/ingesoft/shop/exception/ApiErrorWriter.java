package com.ingesoft.shop.exception;

import java.io.IOException;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Unica via de serializacion del cuerpo de error {@link ApiError} hacia el
 * cliente HTTP.
 */
@Component
public class ApiErrorWriter {

    private final ObjectMapper objectMapper;

    public ApiErrorWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletResponse response, HttpStatus status,
            ErrorCode errorCode, String message) throws IOException {
        write(response, status, errorCode, message, null);
    }

    public void write(HttpServletResponse response, HttpStatus status,
            ErrorCode errorCode, String message, String declinedOrderNumber) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(),
                new ApiError(status.value(), errorCode.name(), message,
                        Instant.now().toString(), declinedOrderNumber));
    }
}
