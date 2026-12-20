package com.naisa.domain.quote.controller;

import org.testcontainers.junit.jupiter.Testcontainers;

/** {@link OfferChangeConcurrencyTest}를 실제 MySQL에서 다시 돌린다. */
@Testcontainers(disabledWithoutDocker = true)
class OfferChangeConcurrencyMySqlTest extends OfferChangeConcurrencyTest implements MySqlQuoteDatabase {
}
