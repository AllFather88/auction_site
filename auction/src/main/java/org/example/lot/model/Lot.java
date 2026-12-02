package org.example.lot.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.TypeAlias;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@Document(collection = "lots")
@TypeAlias("lot")
@CompoundIndex(name = "status_ends_idx", def = "{'status': 1, 'endsAt': 1}")
@CompoundIndex(name = "status_starts_idx", def = "{'status': 1, 'startsAt': 1}")
public class Lot {

	@Id
	private String id;

	private String title;
	private String description;
	private List<String> imageUrls;

	@Indexed
	private String createdByAdminId;

	private BigDecimal startPrice;
	private LotStatus status = LotStatus.PLANNED;
	private Instant startsAt;

	private BigDecimal minPrice;
	private BigDecimal priceDropStep;
	private Long dropIntervalSeconds;

	private Instant endsAt;
	private BigDecimal currentPrice;
	private String currentWinnerId;
	private Integer bidCount = 0;

	private LotType type;
	private Instant createdAt = Instant.now();
	private Instant updatedAt = Instant.now();



}