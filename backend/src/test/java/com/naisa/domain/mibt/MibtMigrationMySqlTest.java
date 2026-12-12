package com.naisa.domain.mibt;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

@Testcontainers(disabledWithoutDocker = true)
class MibtMigrationMySqlTest {

	@Container
	private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

	@Test
	void migratesV6DatabaseThroughMibtV10WithoutLosingExistingUsers() throws Exception {
		Flyway.configure()
			.dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
			.target("6")
			.load()
			.migrate();

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var statement = connection.prepareStatement("""
				INSERT INTO app_user (email, display_name, signup_completed, created_at)
				VALUES (?, ?, TRUE, CURRENT_TIMESTAMP(3))
				""")) {
			statement.setString(1, "existing@example.com");
			statement.setString(2, "existing-user");
			statement.executeUpdate();
		}

		Flyway.configure()
			.dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
			.load()
			.migrate();

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var user = connection.createStatement().executeQuery("""
				SELECT email, mibt_onboarding_status, latest_mibt_result_id
				FROM app_user WHERE email = 'existing@example.com'
				""")) {
			assertThat(user.next()).isTrue();
			assertThat(user.getString("mibt_onboarding_status")).isEqualTo("SKIPPED");
			assertThat(user.getObject("latest_mibt_result_id")).isNull();
		}

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var column = connection.createStatement().executeQuery("""
				SELECT is_nullable, column_default
				FROM information_schema.columns
				WHERE table_schema = DATABASE()
				  AND table_name = 'mibt_result'
				  AND column_name = 'nearby_types'
				""")) {
			assertThat(column.next()).isTrue();
			assertThat(column.getString("is_nullable")).isEqualTo("NO");
			assertThat(column.getString("column_default")).isEmpty();
		}
	}
}
