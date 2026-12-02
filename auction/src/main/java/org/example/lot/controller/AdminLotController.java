
package org.example.lot.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.lot.dto.CreateLotRequest;
import org.example.lot.dto.LotResponse;
import org.example.lot.dto.UpdateLotRequest;
import org.example.lot.services.LotImageService;
import org.example.lot.services.LotService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/admin/lots")
@RequiredArgsConstructor
public class AdminLotController {

	private final LotService lotService;
	private final LotImageService imageUrlService;

	@GetMapping
	public Flux<LotResponse> listAll() {
		return lotService.listAll()
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Mono<LotResponse> create(
			@AuthenticationPrincipal String adminId,
			@Valid @RequestBody CreateLotRequest request) {
		return lotService.create(adminId, request)
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@PutMapping("/{id}")
	public Mono<LotResponse> update(
			@PathVariable String id,
			@Valid @RequestBody UpdateLotRequest request) {
		return lotService.update(id, request)
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@PostMapping("/{id}/cancel")
	public Mono<LotResponse> cancel(@PathVariable String id) {
		return lotService.cancel(id)
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	// Ручное подтверждение продажи администратором
	@PostMapping("/{id}/sold")
	public Mono<LotResponse> markSold(@PathVariable String id) {
		return lotService.markSold(id)
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public Mono<Void> delete(@PathVariable String id) {
		return lotService.delete(id);
	}
}
