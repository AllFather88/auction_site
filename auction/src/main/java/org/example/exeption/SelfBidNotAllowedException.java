package org.example.exeption;

import org.springframework.http.HttpStatus;

public class SelfBidNotAllowedException extends ApiException {
	public SelfBidNotAllowedException() {
		super(HttpStatus.FORBIDDEN.value(), "Admin cannot bid on own lot");
	}
}