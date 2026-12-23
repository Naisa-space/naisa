package com.naisa.domain.user.domain;

/** Published in the withdrawal transaction; consumers act only after commit. */
public record AccountWithdrawn(Long userId) {
}
