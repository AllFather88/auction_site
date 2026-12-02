package org.example.user.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@Document(collection = "users")
public class User {

	@Id
	private String id;

	@Indexed(unique = true)
	private String email;
	private String displayName;
	private String passwordHash;

	private Role role = Role.USER;

	private Instant createdAt = Instant.now();
	private Instant updatedAt = Instant.now();

	public enum Role { USER, ADMIN }
}