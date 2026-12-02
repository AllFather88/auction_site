package org.example.user.security;

import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter implements WebFilter {

	private final JwtService jwtService;

	private static final String BEARER_PREFIX = "Bearer ";

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
		String token = extractToken(exchange);

		if (token == null) {
			return chain.filter(exchange);
		}

		return Mono.fromCallable(() -> jwtService.validateAndGetAuthentication(token))
				.subscribeOn(Schedulers.boundedElastic())
				.flatMap(auth -> chain.filter(exchange)
						.contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
				.onErrorResume(JwtException.class, e -> chain.filter(exchange));
	}

	private String extractToken(ServerWebExchange exchange) {
		String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			return null;
		}
		return header.substring(BEARER_PREFIX.length());
	}
}
