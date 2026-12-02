package org.example.lot.services;


import org.example.bid.dto.BidResponse;
import org.example.lot.dto.LotResponse;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LotEventHub {

	private final ConcurrentHashMap<String, Sinks.Many<ServerSentEvent<Object>>> lotSinks = new ConcurrentHashMap<>();

	private Sinks.Many<ServerSentEvent<Object>> getOrCreateSink(String lotId) {
		return lotSinks.computeIfAbsent(lotId, id ->
				Sinks.many().multicast().onBackpressureBuffer(256, false)
		);
	}

	public Flux<ServerSentEvent<Object>> streamLotEvents(String lotId) {
		Flux<ServerSentEvent<Object>> events = getOrCreateSink(lotId).asFlux();

		Flux<ServerSentEvent<Object>> heartbeat = Flux.interval(Duration.ofSeconds(15))
				.map(seq -> ServerSentEvent.builder()
						.event("ping")
						.data("keep-alive")
						.build());

		return Flux.merge(events, heartbeat);
	}

	public void publishBid(String lotId, BidResponse bid, LotResponse updatedLot) {
		Sinks.Many<ServerSentEvent<Object>> sink = lotSinks.get(lotId);
		if (sink != null) {
			sink.tryEmitNext(ServerSentEvent.builder()
					.event("bid")
					.data(new BidEventPayload(bid, updatedLot))
					.build());
		}
	}

	public void publishLotUpdated(String lotId, LotResponse updatedLot) {
		Sinks.Many<ServerSentEvent<Object>> sink = lotSinks.get(lotId);
		if (sink != null) {
			sink.tryEmitNext(ServerSentEvent.builder()
					.event("lot")
					.data(updatedLot)
					.build());
		}
	}

	public record BidEventPayload(BidResponse bid, LotResponse lot) {}
}