package org.example.user.services;

import org.example.exeption.EmailAlreadyExistsException;
import org.example.exeption.InvalidCredentialsException;
import org.example.exeption.InvalidRefreshTokenException;
import org.example.exeption.UserNotFoundException;
import org.example.user.dto.AuthResponse;
import org.example.user.dto.RegisterRequest;
import org.example.user.model.User;
import org.example.user.model.UserRepository;
import org.example.user.security.JwtService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final ReactiveStringRedisTemplate redisTemplate;

	public Mono<AuthResponse> refresh(String refreshToken) {
		String key = "refresh:" + refreshToken;
		return redisTemplate.opsForValue().get(key)
				.switchIfEmpty(Mono.error(new InvalidRefreshTokenException()))
				.flatMap(userRepository::findById)
				.switchIfEmpty(Mono.error(new UserNotFoundException("from refresh token")))
				.flatMap(user ->
						redisTemplate.delete(key)
								.then(generateTokensAndStoreRefresh(user))
				);
	}

	public Mono<AuthResponse> register(RegisterRequest request) {
		return userRepository.existsByEmail(request.email())
				.flatMap(exists -> {
					if (Boolean.TRUE.equals(exists)) {
						return Mono.error(new EmailAlreadyExistsException(request.email()));
					}
					return encodePassword(request.password())
							.map(hash -> {
								User user = new User();
								user.setEmail(request.email());
								user.setPasswordHash(hash);
								user.setDisplayName(request.displayName());
								return user;
							});
				})
				.flatMap(userRepository::save)
				.onErrorMap(DuplicateKeyException.class,
						e -> new EmailAlreadyExistsException(request.email()))
				.flatMap(this::generateTokensAndStoreRefresh);
	}

	public Mono<AuthResponse> login(String email, String rawPassword) {
		return userRepository.findByEmail(email)
				.switchIfEmpty(Mono.error(new InvalidCredentialsException()))
				.flatMap(user ->
						matchesPassword(rawPassword, user.getPasswordHash())
								.flatMap(ok -> {
									if (!Boolean.TRUE.equals(ok)) {
										return Mono.error(new InvalidCredentialsException());
									}
									return generateTokensAndStoreRefresh(user);
								})
				);
	}
	public Mono<Void> exit(String refreshToken){
		String key = "refresh:" + refreshToken;
		return redisTemplate.delete(key)
				.then();
	}
	private Mono<AuthResponse> generateTokensAndStoreRefresh(User user) {
		String accessToken = jwtService.generateAccessToken(user);
		String refreshToken = jwtService.generateRefreshToken(user);
		String key = "refresh:" + refreshToken;
		return redisTemplate.opsForValue()
				.set(key, user.getId(), Duration.ofDays(7))
				.map(ok -> new AuthResponse(accessToken, refreshToken));
	}

	private Mono<String> encodePassword(String rawPassword) {
		return Mono.fromCallable(() -> passwordEncoder.encode(rawPassword))
				.subscribeOn(Schedulers.boundedElastic());
	}

	private Mono<Boolean> matchesPassword(String rawPassword, String hash) {
		return Mono.fromCallable(() -> passwordEncoder.matches(rawPassword, hash))
				.subscribeOn(Schedulers.boundedElastic());
	}

}