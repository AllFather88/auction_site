
package org.example.lot.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.lot.dto.LotResponse;
import org.example.lot.model.Lot;
import org.example.lot.model.LotStatus;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class LotStatusScheduler {

	private final ReactiveMongoTemplate mongoTemplate;
	private final LotEventHub eventHub;
	private final LotImageService lotImageService;

	@Scheduled(fixedDelay = 5000)
	public void processLotStatuses() {
		Instant now = Instant.now();

		activatePlannedLots(now)
				.thenMany(finishExpiredActiveLots(now))
				.subscribe();
	}

	private Flux<Lot> activatePlannedLots(Instant now) {
		return activateOne(now)
				.expand(lot -> activateOne(now))
				.take(50)
				.doOnNext(lot -> {
					log.info(
							"Lot {} transitioned from PLANNED to ACTIVE",
							lot.getId()
					);

					eventHub.publishLotUpdated(
							lot.getId(),
							LotResponse.from(lot, lotImageService)
					);
				})
				.doOnError(err ->
						log.error("Error while activating planned lots", err)
				);
	}

	private Flux<Lot> finishExpiredActiveLots(Instant now) {
		return finishOne(now)
				.expand(lot -> finishOne(now))
				.take(50)
				.doOnNext(lot -> {
					log.info("Lot {} transitioned to ENDED", lot.getId());

					eventHub.publishLotUpdated(
							lot.getId(),
							LotResponse.from(lot, lotImageService)
					);
				})
				.doOnError(err ->
						log.error("Error while finishing expired lots", err)
				);
	}

	private Mono<Lot> activateOne(Instant now) {
		Query query = new Query(
				Criteria.where("status").is(LotStatus.PLANNED)
						.and("startsAt").lte(now)
						.and("endsAt").gt(now)
		);

		Update update = new Update()
				.set("status", LotStatus.ACTIVE)
				.set("updatedAt", now);

		FindAndModifyOptions options =
				FindAndModifyOptions.options().returnNew(true);

		return mongoTemplate.findAndModify(
				query,
				update,
				options,
				Lot.class
		);
	}

	private Mono<Lot> finishOne(Instant now) {
		Query query = new Query(
				Criteria.where("status").is(LotStatus.ACTIVE)
						.and("endsAt").lte(now)
		);

		Update update = new Update()
				.set("status", LotStatus.ENDED)
				.set("updatedAt", now);

		FindAndModifyOptions options =
				FindAndModifyOptions.options().returnNew(true);

		return mongoTemplate.findAndModify(
				query,
				update,
				options,
				Lot.class
		);
	}
}
