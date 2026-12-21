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
	void migratesV6DatabaseThroughLatestWithoutLosingExistingUsers() throws Exception {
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

		Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
			.target("40").load().migrate();
		try (var connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var statement = connection.createStatement()) {
			statement.executeUpdate("""
				INSERT INTO mibt_result (user_id, mode, result_type, tied_types, nearby_types,
				question_version, scoring_version, completed_at)
				SELECT id, 'DETAILED', 'M12', 'M12', 'M03', 'detailed-v1', 'score-v1', CURRENT_TIMESTAMP(3)
				FROM app_user WHERE email = 'existing@example.com'
				""");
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

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var table = connection.createStatement().executeQuery("""
				SELECT COUNT(*) AS table_count
				FROM information_schema.tables
				WHERE table_schema = DATABASE() AND table_name = 'auth_refresh_token'
				""")) {
			assertThat(table.next()).isTrue();
			assertThat(table.getInt("table_count")).isOne();
		}

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var columns = connection.createStatement().executeQuery("""
				SELECT COUNT(*) AS column_count
				FROM information_schema.columns
				WHERE table_schema = DATABASE() AND table_name = 'ai_message'
				  AND column_name IN ('request_id', 'reply_to_message_id')
				""")) {
			assertThat(columns.next()).isTrue();
			assertThat(columns.getInt("column_count")).isEqualTo(2);
		}

		try (var connection = DriverManager.getConnection(
			MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var history = connection.createStatement().executeQuery("""
				SELECT success FROM flyway_schema_history WHERE version = '13'
				""")) {
			assertThat(history.next()).isTrue();
			assertThat(history.getBoolean("success")).isTrue();
		}
		try (var connection = DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
			var result = connection.createStatement().executeQuery("SELECT * FROM mibt_result")) {
			assertThat(result.next()).isTrue();
			assertThat(result.getString("result_type")).isEqualTo("M12");
			assertThat(result.getString("nearby_types")).isEqualTo("M03");
			assertThat(result.getString("question_version")).isEqualTo("detailed-v1");
			assertThat(result.getString("scoring_version")).isEqualTo("score-v1");
			assertThat(result.getString("scores_json")).isNull();
			assertThat(result.getInt("test_version")).isEqualTo(1);
			assertThat(result.next()).isFalse();
		}
		assertThat(Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
			.load().migrate().migrationsExecuted).isZero();

	}
}
