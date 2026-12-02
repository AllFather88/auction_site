package org.example.lot.model;

import org.example.lot.model.Lot;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;

import java.time.Instant;

public interface LotRepository extends ReactiveMongoRepository<Lot, String> {

	Flux<Lot> findByStatusAndEndsAtAfter(LotStatus status, Instant now);

	Flux<Lot> findAllByStatusAndEndsAtAfter(LotStatus status, Instant now);

	Flux<Lot> findByStatusAndEndsAtBefore(LotStatus status, Instant now);

	Flux<Lot> findByStatusAndStartsAtBefore(LotStatus status, Instant now);

	Flux<Lot> findAllByOrderByCreatedAtDesc();
}