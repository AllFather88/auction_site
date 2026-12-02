package org.example.lot.dto;



import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;


import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.example.lot.model.LotType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreateLotRequest(

		@NotNull(message = "Lot type is required")
		LotType type,

		@NotBlank(message = "Title is required")
		@Size(max = 200, message = "Title must be at most 200 characters")
		String title,

		@Size(max = 5000, message = "Description must be at most 5000 characters")
		String description,

		List<String> imageUrls,

		@NotNull(message = "Start price is required")
		@DecimalMin(value = "0.01", message = "Start price must be positive")
		BigDecimal startPrice,

		@NotNull(message = "Start time is required")
		@Future(message = "Start time must be in the future")
		Instant startsAt,

		@NotNull(message = "End time is required")
		@Future(message = "End time must be in the future")
		Instant endsAt,


		@DecimalMin(value = "0.01", message = "Min price must be positive")
		BigDecimal minPrice,

		@DecimalMin(value = "0.01", message = "Price drop step must be positive")
		BigDecimal priceDropStep,

		@Positive(message = "Drop interval must be positive")
		Long dropIntervalSeconds
) {

	@JsonIgnore
	@AssertTrue(message = "End time must be after start time")
	public boolean isEndTimeValid() {
		if (startsAt == null || endsAt == null) {
			return true; // Отработает @NotNull
		}
		return endsAt.isAfter(startsAt);
	}

	@JsonIgnore
	@AssertTrue(message = "Dutch auction requires minPrice, priceDropStep, and dropIntervalSeconds")
	public boolean isDutchFieldsPresent() {
		if (type != LotType.DUTCH) {
			return true;
		}
		return minPrice != null && priceDropStep != null && dropIntervalSeconds != null;
	}

	@JsonIgnore
	@AssertTrue(message = "Min price must be less than start price for Dutch auction")
	public boolean isDutchPricesValid() {
		if (type != LotType.DUTCH || startPrice == null || minPrice == null) {
			return true;
		}
		return minPrice.compareTo(startPrice) < 0;
	}
}
