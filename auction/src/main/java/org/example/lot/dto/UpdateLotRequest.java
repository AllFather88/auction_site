package org.example.lot.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record UpdateLotRequest(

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
		Instant startsAt,

		@NotNull(message = "End time is required")
		@Future(message = "End time must be in the future")
		Instant endsAt
) {}
