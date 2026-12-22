package com.ingesoft.shop.exception;

import java.io.IOException;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;

/**
 * Manejo global de errores del backend.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Mensaje por defecto cuando una validacion falla sin detalle de campo. */
    private static final String DEFAULT_VALIDATION_MESSAGE = "Datos invalidos en la peticion.";

    private final ApiErrorWriter apiErrorWriter;

    public GlobalExceptionHandler(ApiErrorWriter apiErrorWriter) {
        this.apiErrorWriter = apiErrorWriter;
    }

    /**
     * Errores de negocio: el estado HTTP lo define el codigo.
     */
    @ExceptionHandler(BusinessException.class)
    public void handleBusinessException(BusinessException ex, HttpServletResponse response) throws IOException {
        apiErrorWriter.write(response, ex.getErrorCode().getStatus(), ex.getErrorCode(), ex.getMessage(),
                ex.getDeclinedOrderNumber());
    }

    /**
     * Validacion de {@code @RequestBody} fallida
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public void handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpServletResponse response) throws IOException {
        String message = validationMessage(ex);
        writeError(response, ErrorCode.VALIDATION_ERROR,
                message.isEmpty() ? DEFAULT_VALIDATION_MESSAGE : message);
    }

    /**
     * Validacion de parametros individuales (query, path o headers) fallida
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public void handleConstraintViolation(ConstraintViolationException ex, HttpServletResponse response)
            throws IOException {
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        writeError(response, ErrorCode.VALIDATION_ERROR,
                message.isEmpty() ? DEFAULT_VALIDATION_MESSAGE : message);
    }

    /**
     * Falta un parametro de peticion requerido.
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public void handleMissingParameter(MissingServletRequestParameterException ex,
            HttpServletResponse response) throws IOException {
        writeError(response, ErrorCode.VALIDATION_ERROR,
                "Falta el parametro requerido: " + ex.getParameterName());
    }

    /**
     * Un parametro no se pudo convertir al tipo esperado (p. ej. un UUID invalido
     * en {@code /api/products/{id}}).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public void handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletResponse response)
            throws IOException {
        writeError(response, ErrorCode.VALIDATION_ERROR,
                "El parametro '" + ex.getName() + "' no tiene un valor valido: " + ex.getValue());
    }

    /**
     * Cuerpo de la peticion ilegible (JSON malformado, tipo inesperado, etc.).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public void handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletResponse response)
            throws IOException {
        LOGGER.debug("Cuerpo de peticion no legible: {}", ex.getMessage());
        writeError(response, ErrorCode.VALIDATION_ERROR, "El cuerpo de la peticion no es un JSON valido.");
    }

    /**
     * La ruta no existe (ningun handler la atiende).
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public void handleNoHandlerFound(NoHandlerFoundException ex, HttpServletResponse response) throws IOException {
        writeError(response, ErrorCode.NOT_FOUND,
                "Ruta no encontrada: " + ex.getHttpMethod() + " " + ex.getRequestURL());
    }

    /**
     * El metodo HTTP no esta permitido sobre la ruta.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public void handleMethodNotSupported(HttpRequestMethodNotSupportedException ex, HttpServletResponse response)
            throws IOException {
        writeError(response, ErrorCode.METHOD_NOT_ALLOWED,
                "Metodo " + ex.getMethod() + " no permitido; metodos aceptados: "
                        + String.join(", ", ex.getSupportedMethods()));
    }

    /**
     * Cualquier {@code AccessDeniedException} no cubierta por {@code @PreAuthorize} se mapea a 403.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException ex, HttpServletResponse response) throws IOException {
        writeError(response, ErrorCode.FORBIDDEN, "Acceso denegado: falta un rol requerido.");
    }

    /**
     * Cualquier {@code AuthenticationException} se mapea a 401.
     */
    @ExceptionHandler(AuthenticationException.class)
    public void handleAuthentication(AuthenticationException ex, HttpServletResponse response) throws IOException {
        writeError(response, ErrorCode.UNAUTHORIZED, "No autenticado: falta el token JWT o no es valido.");
    }

    /**
     * Última línea de defensa: cualquier excepción no controlada se mapea a 500.
     */
    @ExceptionHandler(Exception.class)
    public void handleUnexpected(Exception ex, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        LOGGER.error("Error no controlado en {} {}: {}",
                request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);
        writeError(response, ErrorCode.INTERNAL_ERROR, "Error interno del servidor.");
    }

    private void writeError(HttpServletResponse response, ErrorCode errorCode, String message) throws IOException {
        apiErrorWriter.write(response, errorCode.getStatus(), errorCode, message);
    }

    /**
     * Junta los errores de campo de un {@code @Valid} en un mensaje unico,
     * ordenado alfabeticamente para que sea determinista
     */
    private String validationMessage(MethodArgumentNotValidException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
    }
}
