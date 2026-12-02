
package org.example.lot.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.example.lot.model.Lot;
import org.example.lot.model.LotStatus;
import org.example.lot.model.LotType;
import org.example.lot.services.LotImageService;


import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;




@JsonInclude(JsonInclude.Include.NON_NULL)
public record LotResponse(
		String id,
		LotType type,
		String title,
		String description,
		List<String> imageUrls,
		BigDecimal startPrice,
		BigDecimal currentPrice,
		BigDecimal minPrice,
		BigDecimal priceDropStep,
		Long dropIntervalSeconds,
		String currentWinnerId,
		Integer bidCount,
		LotStatus status,
		Instant startsAt,
		Instant endsAt,
		Instant createdAt,
		Instant updatedAt
) {

	public static LotResponse from(
			Lot lot,
			LotImageService imageUrlService
	) {
		List<String> urls = lot.getImageUrls() == null
				? List.of()
				: lot.getImageUrls()
				.stream()
				.map(imageUrlService::getImageUrl)
				.toList();

		return new LotResponse(
				lot.getId(),
				lot.getType(),
				lot.getTitle(),
				lot.getDescription(),
				urls,
				lot.getStartPrice(),
				lot.getCurrentPrice(),
				lot.getMinPrice(),
				lot.getPriceDropStep(),
				lot.getDropIntervalSeconds(),
				lot.getCurrentWinnerId(),
				lot.getBidCount(),
				lot.getStatus(),
				lot.getStartsAt(),
				lot.getEndsAt(),
				lot.getCreatedAt(),
				lot.getUpdatedAt()
		);
	}
}
