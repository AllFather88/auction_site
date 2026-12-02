package org.example.bid.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.example.bid.dto.BidResponse;
import org.example.bid.model.Bid;
import org.example.bid.model.BidRepository;

import org.example.exeption.BidTooLowException;
import org.example.exeption.LotNotActiveException;
import org.example.exeption.LotNotFoundException;
import org.example.exeption.SelfBidNotAllowedException;

import org.example.lot.dto.LotResponse;
import org.example.lot.model.Lot;
import org.example.lot.model.LotRepository;
import org.example.lot.model.LotStatus;
import org.example.lot.model.LotType;

import org.example.lot.services.LotEventHub;
import org.example.lot.services.LotImageService;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class BidService {

	private final LotRepository lotRepository;
	private final BidRepository bidRepository;
	private final ReactiveMongoTemplate mongoTemplate;
	private final LotEventHub eventHub;
	private final LotImageService lotImageService;

	public Mono<Bid> placeBid(
			String lotId,
			String userId,
			BigDecimal amount
	) {
		if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
			return Mono.error(new IllegalArgumentException("Bid amount must be positive"));
		}

		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(new LotNotFoundException(lotId)))
				.flatMap(lot -> {
					Instant now = Instant.now();

					if (lot.getStatus() != LotStatus.ACTIVE
							|| (lot.getEndsAt() != null && !now.isBefore(lot.getEndsAt()))) {
						return Mono.error(new LotNotActiveException(lotId, String.valueOf(lot.getStatus())));
					}

					if (lot.getCreatedByAdminId() != null && lot.getCreatedByAdminId().equals(userId)) {
						return Mono.error(new SelfBidNotAllowedException());
					}

					if (lot.getType() == LotType.DUTCH) {
						return processDutchBid(lot, userId, amount, now);
					} else {
						return processEnglishBid(lot, userId, amount, now);
					}
				});
	}


	private Mono<Bid> processEnglishBid(Lot lot, String userId, BigDecimal amount, Instant now) {
		Bid bid = buildBid(lot.getId(), userId, amount, now);

		Query query = new Query(
				Criteria.where("_id").is(lot.getId())
						.and("status").is(LotStatus.ACTIVE)
						.and("currentPrice").lt(amount)
						.andOperator(
								new Criteria().orOperator(
										Criteria.where("endsAt").is(null),
										Criteria.where("endsAt").gt(now)
								)
						)
		);

		Update update = new Update()
				.set("currentPrice", amount)
				.set("currentWinnerId", userId)
				.set("updatedAt", now)
				.inc("bidCount", 1);

		return executeAtomicUpdateAndSave(query, update, bid, "Bid must be higher than current price");
	}



	private Mono<Bid> processDutchBid(Lot lot, String userId, BigDecimal amount, Instant now) {
		BigDecimal actualDutchPrice = calculateCurrentDutchPrice(lot, now);

		// Покупатель должен предложить сумму не меньше текущей цены на этот момент
		if (amount.compareTo(actualDutchPrice) < 0) {
			return Mono.error(new BidTooLowException(
					"Bid is lower than current Dutch auction price: " + actualDutchPrice
			));
		}


		Bid bid = buildBid(lot.getId(), userId, actualDutchPrice, now);


		Query query = new Query(
				Criteria.where("_id").is(lot.getId())
						.and("status").is(LotStatus.ACTIVE)
						.andOperator(
								new Criteria().orOperator(
										Criteria.where("endsAt").is(null),
										Criteria.where("endsAt").gt(now)
								)
						)
		);

		Update update = new Update()
				.set("status", LotStatus.ENDED)
				.set("endsAt", now)
				.set("currentPrice", actualDutchPrice)
				.set("currentWinnerId", userId)
				.set("updatedAt", now)
				.inc("bidCount", 1);

		return executeAtomicUpdateAndSave(query, update, bid, "Lot has already been bought or ended");
	}


	public BigDecimal calculateCurrentDutchPrice(Lot lot, Instant now) {
		if (lot.getStartsAt() == null || !now.isAfter(lot.getStartsAt())) {
			return lot.getStartPrice();
		}

		long elapsedSeconds = Duration.between(lot.getStartsAt(), now).getSeconds();
		long intervalsPassed = elapsedSeconds / lot.getDropIntervalSeconds();

		if (intervalsPassed <= 0) {
			return lot.getStartPrice();
		}

		BigDecimal totalDrop = lot.getPriceDropStep().multiply(BigDecimal.valueOf(intervalsPassed));
		BigDecimal calculatedPrice = lot.getStartPrice().subtract(totalDrop);

		if (lot.getMinPrice() != null && calculatedPrice.compareTo(lot.getMinPrice()) < 0) {
			return lot.getMinPrice();
		}

		return calculatedPrice;
	}

	private Mono<Bid> executeAtomicUpdateAndSave(Query query, Update update, Bid bid, String errorMessage) {
		FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true);

		return mongoTemplate.findAndModify(query, update, options, Lot.class)
				.switchIfEmpty(Mono.error(new BidTooLowException(errorMessage)))
				.flatMap(updatedLot ->
						bidRepository.save(bid)
								.doOnSuccess(ignored ->
										eventHub.publishBid(
												bid.getLotId(),
												BidResponse.from(bid),
												LotResponse.from(updatedLot, lotImageService)
										)
								)
								.thenReturn(bid)
				);
	}

	private Bid buildBid(String lotId, String userId, BigDecimal amount, Instant now) {
		Bid bid = new Bid();
		bid.setLotId(lotId);
		bid.setUserId(userId);
		bid.setAmount(amount);
		bid.setPlacedAt(now);
		bid.setStatus(Bid.BidStatus.ACCEPTED);
		return bid;
	}

	public Flux<Bid> getLotHistory(String lotId) {
		return bidRepository.findAllByLotIdOrderByPlacedAtDesc(lotId);
	}
}
