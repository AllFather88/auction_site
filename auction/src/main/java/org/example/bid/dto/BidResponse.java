package org.example.bid.dto;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.example.bid.model.Bid;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BidResponse {

	private String id;
	private String lotId;
	private String userId;
	private String userDisplayName;
	private BigDecimal amount;
	private Instant placedAt;
	private Bid.BidStatus status;

	public static BidResponse from(Bid bid) {
		return new BidResponse(
				bid.getId(),
				bid.getLotId(),
				bid.getUserId(),
				null,
				bid.getAmount(),
				bid.getPlacedAt(),
				bid.getStatus()
		);
	}
}