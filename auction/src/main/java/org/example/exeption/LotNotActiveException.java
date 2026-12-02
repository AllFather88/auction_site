package org.example.exeption;

import org.springframework.http.HttpStatus;

public class LotNotActiveException extends ApiException {
	public LotNotActiveException(String lotId, String currentStatus) {
		super(
				HttpStatus.CONFLICT.value(),
				"Lot " + lotId + " is not active (current status: " + currentStatus + ")"
		);
	}
}