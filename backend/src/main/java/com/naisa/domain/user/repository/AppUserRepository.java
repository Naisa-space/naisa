package com.naisa.domain.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.naisa.domain.user.domain.AppUser;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
}
