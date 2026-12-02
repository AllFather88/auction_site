package org.example.exeption;



import org.springframework.http.HttpStatus;

public class LotInvalidStateException extends ApiException {
	public LotInvalidStateException(String message) {
		super(HttpStatus.CONFLICT.value(), message);   // 409
	}
}