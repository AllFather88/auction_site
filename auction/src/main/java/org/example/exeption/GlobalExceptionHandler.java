package org.example.exeption;

import io.jsonwebtoken.JwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public Mono<ResponseEntity<ErrorResponse>> handleApiException(
			ApiException ex, ServerWebExchange exchange) {
		log.warn("API error: {} at {}", ex.getMessage(), exchange.getRequest().getPath());
		return Mono.just(ResponseEntity
				.status(ex.getStatus())
				.body(ErrorResponse.of(ex.getStatus(), ex.getMessage(),
						exchange.getRequest().getPath().value())));
	}

	//  Безопасность
	@ExceptionHandler(JwtException.class)
	public Mono<ResponseEntity<ErrorResponse>> handleJwt(JwtException ex) {
		return Mono.just(ResponseEntity
				.status(HttpStatus.UNAUTHORIZED)
				.body(ErrorResponse.of(401, "Invalid or expired token", null)));
	}
	@ExceptionHandler(AccessDeniedException.class)
	public Mono<ResponseEntity<ErrorResponse>> handleAccessDenied(AccessDeniedException ex) {
		return Mono.just(ResponseEntity
				.status(HttpStatus.FORBIDDEN)
				.body(ErrorResponse.of(403, "Access denied", null)));
	}

	// Валидация
	@ExceptionHandler(WebExchangeBindException.class)
	public Mono<ResponseEntity<ErrorResponse>> handleValidation(WebExchangeBindException ex) {
		String message = ex.getFieldErrors().stream()
				.map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
				.reduce((a, b) -> a + "; " + b)
				.orElse("Validation failed");
		return Mono.just(ResponseEntity
				.badRequest()
				.body(ErrorResponse.of(400, message, null)));
	}

	//  Fallback
	@ExceptionHandler(Exception.class)
	public Mono<ResponseEntity<ErrorResponse>> handleAll(Exception ex) {
		log.error("Unhandled exception", ex);
		return Mono.just(ResponseEntity
				.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(ErrorResponse.of(500, "Internal server error", null)));
	}

	// DTO
	public record ErrorResponse(
			int status,
			String error,
			String path,
			Instant timestamp) {

		static ErrorResponse of(int status, String error, String path) {
			return new ErrorResponse(status, error, path, Instant.now());
		}
	}
}