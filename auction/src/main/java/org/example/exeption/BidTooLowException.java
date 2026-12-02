package org.example.exeption;

import org.springframework.http.HttpStatus;

public class BidTooLowException extends ApiException {
	public BidTooLowException(String message) {
		super(HttpStatus.CONFLICT.value(), message); // 409 Conflict
	}
}