package com.naisa.domain.quote.controller;

import org.testcontainers.junit.jupiter.Testcontainers;

/** {@link ProjectMatchConcurrencyTest}를 실제 MySQL에서 다시 돌린다. */
@Testcontainers(disabledWithoutDocker = true)
class ProjectMatchConcurrencyMySqlTest extends ProjectMatchConcurrencyTest implements MySqlQuoteDatabase {
}
