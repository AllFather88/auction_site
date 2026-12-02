package org.example.lot.services;

import lombok.RequiredArgsConstructor;
import org.example.exeption.LotInvalidStateException;
import org.example.exeption.LotNotFoundException;
import org.example.lot.dto.CreateLotRequest;
import org.example.lot.dto.UpdateLotRequest;
import org.example.lot.model.Lot;
import org.example.lot.model.LotRepository;
import org.example.lot.model.LotStatus;
import org.example.lot.model.LotType;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LotService {

	private final LotRepository lotRepository;
	private final LotImageService lotImageService;

	/**
	 * Публичный каталог:
	 * PLANNED, ACTIVE, ENDED, SOLD.
	 * CANCELLED не отображаются.
	 */
	public Flux<Lot> listPublic() {
		return lotRepository.findAllByOrderByCreatedAtDesc()
				.filter(lot -> lot.getStatus() != LotStatus.CANCELLED);
	}

	/**
	 * Администратор подтверждает продажу
	 * только завершённого лота.
	 */
	public Mono<Lot> markSold(String lotId) {
		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(new LotNotFoundException(lotId)))
				.flatMap(lot -> {
					if (lot.getStatus() != LotStatus.ENDED) {
						return Mono.error(
								new LotInvalidStateException(
										"Only ENDED lots can be marked as SOLD. Current: " + lot.getStatus()
								)
						);
					}

					if (lot.getEndsAt() == null || lot.getEndsAt().isAfter(Instant.now())) {
						return Mono.error(
								new LotInvalidStateException("Lot auction has not finished yet")
						);
					}

					lot.setStatus(LotStatus.SOLD);
					lot.setUpdatedAt(Instant.now());

					return lotRepository.save(lot);
				});
	}

	/**
	 * Получить лот по ID.
	 */
	public Mono<Lot> getById(String id) {
		return lotRepository.findById(id)
				.switchIfEmpty(Mono.error(new LotNotFoundException(id)));
	}

	public Mono<Lot> setImages(String lotId, List<String> keys) {
		String prefix = "lots/" + lotId + "/";

		if (keys.stream().anyMatch(k -> !k.startsWith(prefix))) {
			return Mono.error(new LotInvalidStateException("Invalid image key"));
		}

		return lotRepository.findById(lotId)
				.flatMap(lot -> {
					lot.setImageUrls(keys);
					lot.setUpdatedAt(Instant.now());
					return lotRepository.save(lot);
				});
	}

	/**
	 * Создание лота.
	 * Начальный статус PLANNED.
	 */
	public Mono<Lot> create(String adminId, CreateLotRequest request) {
		validateTimeRange(request.startsAt(), request.endsAt());

		LotType type = request.type() != null ? request.type() : LotType.ENGLISH;

		if (type == LotType.DUTCH) {
			validateDutchParams(request);
		}

		Lot lot = new Lot();
		lot.setType(type);
		lot.setTitle(request.title());
		lot.setDescription(request.description());
		lot.setImageUrls(request.imageUrls());
		lot.setCreatedByAdminId(adminId);
		lot.setStartPrice(request.startPrice());
		lot.setCurrentPrice(request.startPrice());
		lot.setStartsAt(request.startsAt());
		lot.setEndsAt(request.endsAt());
		lot.setStatus(LotStatus.PLANNED);
		lot.setBidCount(0);

		if (type == LotType.DUTCH) {
			lot.setMinPrice(request.minPrice());
			lot.setPriceDropStep(request.priceDropStep());
			lot.setDropIntervalSeconds(request.dropIntervalSeconds());
		} else {
			lot.setMinPrice(null);
			lot.setPriceDropStep(null);
			lot.setDropIntervalSeconds(null);
		}

		lot.setCreatedAt(Instant.now());
		lot.setUpdatedAt(Instant.now());

		return lotRepository.save(lot);
	}

	/**
	 * Редактирование разрешено только PLANNED.
	 */
	public Mono<Lot> update(String lotId, UpdateLotRequest request) {
		validateTimeRange(request.startsAt(), request.endsAt());

		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(new LotNotFoundException(lotId)))
				.flatMap(lot -> {
					if (lot.getStatus() != LotStatus.PLANNED) {
						return Mono.error(
								new LotInvalidStateException(
										"Lot can be edited only in PLANNED status, current: " + lot.getStatus()
								)
						);
					}

					if (lot.getType() == LotType.DUTCH
							&& lot.getMinPrice() != null
							&& lot.getMinPrice().compareTo(request.startPrice()) >= 0) {
						return Mono.error(
								new LotInvalidStateException(
										"Start price must be greater than min price for Dutch auction"
								)
						);
					}

					lot.setTitle(request.title());
					lot.setDescription(request.description());
					lot.setImageUrls(request.imageUrls());
					lot.setStartPrice(request.startPrice());
					lot.setCurrentPrice(request.startPrice());
					lot.setStartsAt(request.startsAt());
					lot.setEndsAt(request.endsAt());
					lot.setUpdatedAt(Instant.now());

					return lotRepository.save(lot);
				});
	}

	/**
	 * Отмена лота.
	 */
	public Mono<Lot> cancel(String lotId) {
		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(new LotNotFoundException(lotId)))
				.flatMap(lot -> {
					if (lot.getStatus() == LotStatus.SOLD) {
						return Mono.error(new LotInvalidStateException("Cannot cancel SOLD lot"));
					}

					if (lot.getStatus() == LotStatus.CANCELLED) {
						return Mono.just(lot);
					}

					lot.setStatus(LotStatus.CANCELLED);
					lot.setUpdatedAt(Instant.now());

					return lotRepository.save(lot);
				});
	}

	/**
	 * Удаление разрешено только PLANNED и CANCELLED.
	 */
	public Mono<Void> delete(String lotId) {
		return lotRepository.findById(lotId)
				.switchIfEmpty(Mono.error(new LotNotFoundException(lotId)))
				.flatMap(lot -> {
					if (lot.getStatus() == LotStatus.ACTIVE
							|| lot.getStatus() == LotStatus.ENDED
							|| lot.getStatus() == LotStatus.SOLD) {
						return Mono.error(
								new LotInvalidStateException(
										"Cannot delete lot in status " + lot.getStatus() + ". Cancel it first."
								)
						);
					}

					return lotRepository.delete(lot)
							.then(lotImageService.deleteImages(lotId));
				});
	}

	/**
	 * Все лоты для админ-панели.
	 */
	public Flux<Lot> listAll() {
		return lotRepository.findAllByOrderByCreatedAtDesc();
	}

	private void validateTimeRange(Instant startsAt, Instant endsAt) {
		if (!startsAt.isBefore(endsAt)) {
			throw new LotInvalidStateException("startsAt must be before endsAt");
		}

		if (endsAt.isBefore(Instant.now())) {
			throw new LotInvalidStateException("endsAt must be in the future");
		}
	}

	private void validateDutchParams(CreateLotRequest request) {
		if (request.minPrice() == null
				|| request.priceDropStep() == null
				|| request.dropIntervalSeconds() == null) {
			throw new LotInvalidStateException(
					"Dutch auction requires minPrice, priceDropStep, and dropIntervalSeconds"
			);
		}

		if (request.minPrice().compareTo(request.startPrice()) >= 0) {
			throw new LotInvalidStateException(
					"Min price must be less than start price for Dutch auction"
			);
		}

		if (request.dropIntervalSeconds() <= 0) {
			throw new LotInvalidStateException("Drop interval must be positive");
		}
	}
}