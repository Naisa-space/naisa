package com.naisa.domain.quote.controller;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

/**
 * H2 대신 운영과 같은 MySQL 8.4에서 돌린다. 스키마도 H2용 파일이 아니라 Flyway 마이그레이션으로 만든다.
 * 잠금·격리 수준의 동작은 엔진마다 달라 동시성 테스트에만 쓴다. 컨테이너는 테스트 JVM이 끝날 때 정리된다.
 */
interface MySqlQuoteDatabase {

	MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

	@DynamicPropertySource
	static void useMySql(DynamicPropertyRegistry registry) {
		MYSQL.start();
		registry.add("spring.datasource.url", () -> MYSQL.getJdbcUrl() + "?serverTimezone=Asia/Seoul&characterEncoding=UTF-8");
		registry.add("spring.datasource.username", MYSQL::getUsername);
		registry.add("spring.datasource.password", MYSQL::getPassword);
		registry.add("spring.sql.init.mode", () -> "never");
		registry.add("spring.flyway.enabled", () -> "true");
	}
}
