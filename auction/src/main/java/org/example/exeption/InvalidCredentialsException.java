package org.example.exeption;



import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends ApiException {
	public InvalidCredentialsException() {
		super(HttpStatus.UNAUTHORIZED.value(), "Invalid credentials");
	}
}