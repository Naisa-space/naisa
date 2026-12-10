package com.naisa.global.security;

import java.util.Collection;
import java.util.Map;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

public record NaisaOAuth2User(
	Long userId,
	String displayName,
	Map<String, Object> attributes,
	Collection<? extends GrantedAuthority> authorities) implements OAuth2User {

	@Override
	public String getName() {
		return userId.toString();
	}

	@Override
	public Map<String, Object> getAttributes() {
		return attributes;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return authorities;
	}
}
