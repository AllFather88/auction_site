package org.example.user.security;



import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.user.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

@Service
public class JwtService {

	@Value("${jwt.secret}")
	private String secret;

	private static final long ACCESS_TTL_MS = 30 * 60 * 1000L;          // 30 мин
	private static final long REFRESH_TTL_MS = 7 * 24 * 60 * 60 * 1000L; // 7 дней

	public String generateAccessToken(User user) {
		return Jwts.builder()
				.subject(user.getId())
				.claim("email", user.getEmail())
				.claim("role", user.getRole().name())
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + ACCESS_TTL_MS))
				.signWith(signingKey())
				.compact();
	}

	public String generateRefreshToken(User user) {
		return Jwts.builder()
				.subject(user.getId())
				.issuedAt(new Date())
				.expiration(new Date(System.currentTimeMillis() + REFRESH_TTL_MS))
				.signWith(signingKey())
				.compact();
	}

	/**
	 * Парсит токен и проверяет подпись + срок. Бросает JwtException, если токен невалиден.
	 */
	public Claims parse(String token) {
		return Jwts.parser()
				.verifyWith(signingKey())
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}

	/**
	 * Возвращает Authentication для SecurityContext, если токен валиден.
	 * Если токен невалиден — бросает JwtException.
	 */
	public Authentication validateAndGetAuthentication(String token) {
		Claims claims = parse(token);
		String userId = claims.getSubject();
		String role = claims.get("role", String.class);

		List<SimpleGrantedAuthority> authorities = (role != null)
				? List.of(new SimpleGrantedAuthority("ROLE_" + role))
				: List.of();

		return new UsernamePasswordAuthenticationToken(userId, null, authorities);
	}

	private SecretKey signingKey() {
		return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}
}