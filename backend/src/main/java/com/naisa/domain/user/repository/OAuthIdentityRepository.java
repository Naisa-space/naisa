package com.naisa.domain.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.naisa.domain.user.domain.OAuthIdentity;
import com.naisa.domain.user.domain.OAuthProvider;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, Long> {

	@EntityGraph(attributePaths = "user")
	Optional<OAuthIdentity> findByProviderAndSubject(OAuthProvider provider, String subject);
}
