package org.example.user.model;




import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface UserRepository extends ReactiveMongoRepository<User, String> {

	Mono<User> findByEmail(String email);

	Mono<Boolean> existsByEmail(String email);
}