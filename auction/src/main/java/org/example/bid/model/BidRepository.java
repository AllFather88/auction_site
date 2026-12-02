package org.example.bid.model;


import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;

public interface BidRepository extends ReactiveMongoRepository<Bid, String> {
	Flux<Bid> findByLotIdOrderByPlacedAtDesc(String lotId);
	Flux<Bid> findAllByLotIdOrderByPlacedAtDesc(String lotId);
}
