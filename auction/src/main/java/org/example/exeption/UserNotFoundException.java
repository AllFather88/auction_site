package org.example.exeption;

import org.springframework.http.HttpStatus;

public class UserNotFoundException extends ApiException {
	public UserNotFoundException(String userId) {
		super(HttpStatus.NOT_FOUND.value(), "User not found: " + userId);
	}
}