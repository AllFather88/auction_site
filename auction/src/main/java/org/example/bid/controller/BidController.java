package org.example.bid.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.bid.dto.BidResponse;
import org.example.bid.dto.PlaceBidRequest;
import org.example.bid.model.Bid;
import org.example.bid.services.BidService;
import org.example.user.model.User;
import org.example.user.model.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/lots/{lotId}/bids")
@RequiredArgsConstructor
public class BidController {

	private final BidService bidService;
	private final UserRepository userRepository;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Mono<BidResponse> placeBid(
			@PathVariable String lotId,
			@AuthenticationPrincipal String userId,
			@Valid @RequestBody(required = false) PlaceBidRequest request) {

		return bidService.placeBid(lotId, userId, request != null ? request.amount() : null)
				.map(BidResponse::from);
	}

	@GetMapping
	public Flux<BidResponse> getHistory(
			@PathVariable String lotId,
			Authentication authentication) {

		boolean isAdmin = authentication != null &&
				authentication.getAuthorities().stream()
						.anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

		return bidService.getLotHistory(lotId)
				.collectList()
				.flatMapMany(bids -> {
					if (bids.isEmpty()) {
						return Flux.empty();
					}

					Set<String> userIds = bids.stream()
							.map(Bid::getUserId)
							.filter(Objects::nonNull)
							.collect(Collectors.toSet());

					return userRepository.findAllById(userIds)
							.collectMap(User::getId, Function.identity())
							.flatMapMany(usersMap -> Flux.fromIterable(bids)
									.map(bid -> mapToBidResponse(bid, usersMap, isAdmin))
							);
				});
	}

	private BidResponse mapToBidResponse(Bid bid, Map<String, User> usersMap, boolean isAdmin) {
		if (bid.getUserId() == null) {
			throw new IllegalStateException("Bid has no userId: " + bid.getId());
		}

		BidResponse response = BidResponse.from(bid);
		User bidUser = usersMap.get(bid.getUserId());

		if (bidUser == null) {
			response.setUserDisplayName("Deleted user");
		} else {
			response.setUserDisplayName(
					isAdmin ? bidUser.getEmail() : bidUser.getDisplayName()
			);
		}

		return response;
	}
}
