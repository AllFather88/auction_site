
package org.example.lot.controller;

import lombok.RequiredArgsConstructor;
import org.example.lot.services.LotEventHub;
import org.example.lot.dto.LotResponse;
import org.example.lot.services.LotImageService;
import org.example.lot.services.LotService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/lots")
@RequiredArgsConstructor
public class LotController {

	private final LotService lotService;
	private final LotImageService imageUrlService;
	private final LotEventHub eventHub;

	// Публичный каталог: запланированные, текущие и завершённые
	@GetMapping
	public Flux<LotResponse> listPublicLots() {
		return lotService.listPublic()
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@GetMapping("/{id}")
	public Mono<LotResponse> getById(@PathVariable String id) {
		return lotService.getById(id)
				.map(lot -> LotResponse.from(lot, imageUrlService));
	}

	@GetMapping(
			value = "/{id}/stream",
			produces = MediaType.TEXT_EVENT_STREAM_VALUE
	)
	public Flux<ServerSentEvent<Object>> stream(@PathVariable String id) {
		return lotService.getById(id)
				.thenMany(eventHub.streamLotEvents(id));
	}
}
