package org.example.bid.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "bids")
@CompoundIndex(name = "lot_amount_idx", def = "{'lotId': 1, 'amount': -1}")
@CompoundIndex(name = "lot_time_idx",  def = "{'lotId': 1, 'placedAt': -1}")
public class Bid {

	@Id
	private String id;


	private String lotId;

	@Indexed
	private String userId;

	private BigDecimal amount;

	@Indexed
	private Instant placedAt = Instant.now();


	private BidStatus status = BidStatus.ACCEPTED;
	private String rejectedReason;



	public enum BidStatus { ACCEPTED, REJECTED, OUTBID }
}