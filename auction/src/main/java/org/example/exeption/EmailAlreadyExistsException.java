package org.example.exeption;


import org.springframework.http.HttpStatus;

public class EmailAlreadyExistsException extends ApiException {
	public EmailAlreadyExistsException(String email) {
		super(HttpStatus.CONFLICT.value(), "Email already registered: " + email);
	}
}