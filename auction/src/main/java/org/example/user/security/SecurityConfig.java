package org.example.user.security;


import org.springframework.boot.autoconfigure.security.reactive.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

	@Bean
	public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, JwtService jwtService) {
		JwtAuthFilter jwtAuthFilter = new JwtAuthFilter(jwtService);
		return http
				.csrf(ServerHttpSecurity.CsrfSpec::disable)
				.httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
				.formLogin(ServerHttpSecurity.FormLoginSpec::disable)
				.authorizeExchange(exchanges -> exchanges
						.matchers(PathRequest.toStaticResources().atCommonLocations()).permitAll()
						.pathMatchers(HttpMethod.GET,
								"/",
								"/*.html",
								"/*.css",
								"/*.js",
								"/*.ico",
								"/*.png",
								"/*.jpg",
								"/*.svg",
								"/js/**",
								"/css/**",
								"/fonts/**"
						).permitAll()
						.pathMatchers("/api/auth/**").permitAll()
						.pathMatchers(HttpMethod.GET, "/api/lots/**").permitAll()
						.pathMatchers("/api/admin/**").hasRole("ADMIN")
						.anyExchange().authenticated()
				)
				.addFilterAt(jwtAuthFilter, SecurityWebFiltersOrder.AUTHENTICATION)
				.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
