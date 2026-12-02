package org.example.exeption;

import org.springframework.http.HttpStatus;

public class LotNotFoundException extends ApiException {
	public LotNotFoundException(String lotId) {
		super(HttpStatus.NOT_FOUND.value(), "Lot not found: " + lotId);
	}
}