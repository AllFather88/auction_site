package org.example.exeption;

import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends ApiException {
	public InvalidRefreshTokenException() {
		super(HttpStatus.UNAUTHORIZED.value(), "Refresh token expired or invalid");
	}
}