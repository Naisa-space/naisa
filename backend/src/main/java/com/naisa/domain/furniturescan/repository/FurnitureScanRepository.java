package com.naisa.domain.furniturescan.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.furniturescan.domain.FurnitureScan;

/**
 * 사진 분석 작업(furniture_scan). 상태는 PENDING → PROCESSING → DONE·FAILED로만 간다.
 * 바꿀 때 지금 상태를 조건에 넣어, 늦게 끝난 작업이 이미 정리된 작업을 되살리지 못하게 한다.
 */
@Mapper
public interface FurnitureScanRepository {

	String COLUMNS = """
		id, project_id, requested_by, status, spec, error_message, cached, attempts, input_tokens, output_tokens,
		latency_ms, created_at, updated_at
		""";

	@Insert("""
		INSERT INTO furniture_scan (project_id, requested_by, image_hash, prompt_version, status, spec, cached,
			created_at, updated_at)
		VALUES (#{scan.projectId}, #{scan.requestedBy}, #{scan.imageHash}, #{scan.promptVersion}, #{scan.status},
			#{scan.spec}, #{scan.cached}, #{scan.now}, #{scan.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "scan.id", keyColumn = "id")
	int insert(@Param("scan") NewScan scan);

	@Select("SELECT " + COLUMNS + " FROM furniture_scan WHERE id = #{id} AND project_id = #{projectId}")
	Optional<FurnitureScan> find(@Param("id") Long id, @Param("projectId") Long projectId);

	/** 같은 사진·같은 지시문으로 끝난 가장 최근 결과. 다른 프로젝트의 결과도 쓴다(사진은 남기지 않고 사양만 같다). */
	@Select("""
		SELECT spec FROM furniture_scan
		WHERE image_hash = #{hash} AND prompt_version = #{version} AND status = 'DONE'
		ORDER BY id DESC LIMIT 1
		""")
	Optional<String> findCachedSpec(@Param("hash") byte[] hash, @Param("version") int version);

	/** 한도에 세는 호출: 이 시각 뒤에 만든, 재사용하지 않은 작업 */
	@Select("""
		SELECT COUNT(*) FROM furniture_scan
		WHERE requested_by = #{userId} AND created_at >= #{since} AND cached = FALSE
		""")
	int countCallsSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

	@Update("""
		UPDATE furniture_scan SET status = 'PROCESSING', updated_at = #{now}
		WHERE id = #{id} AND status = 'PENDING'
		""")
	int start(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE furniture_scan SET attempts = #{attempts}, updated_at = #{now}
		WHERE id = #{id} AND status = 'PROCESSING'
		""")
	int recordAttempt(@Param("id") Long id, @Param("attempts") int attempts, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE furniture_scan SET status = 'DONE', spec = #{spec}, attempts = #{attempts},
			input_tokens = #{inputTokens}, output_tokens = #{outputTokens}, latency_ms = #{latencyMs}, updated_at = #{now}
		WHERE id = #{id} AND status = 'PROCESSING'
		""")
	int complete(@Param("id") Long id, @Param("spec") String spec, @Param("attempts") int attempts,
		@Param("inputTokens") int inputTokens, @Param("outputTokens") int outputTokens,
		@Param("latencyMs") int latencyMs, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE furniture_scan SET status = 'FAILED', error_message = #{message}, updated_at = #{now}
		WHERE id = #{id} AND status IN ('PENDING', 'PROCESSING')
		""")
	int fail(@Param("id") Long id, @Param("message") String message, @Param("now") LocalDateTime now);

	/** 서버가 멈췄거나 다시 시작해 끝나지 못한 작업. 원본 사진을 남기지 않아 이어서 할 수 없다. */
	@Update("""
		UPDATE furniture_scan SET status = 'FAILED', error_message = #{message}, updated_at = #{now}
		WHERE status IN ('PENDING', 'PROCESSING') AND updated_at < #{cutoff}
		""")
	int failStale(@Param("cutoff") LocalDateTime cutoff, @Param("message") String message,
		@Param("now") LocalDateTime now);

	@Delete("DELETE FROM furniture_scan")
	int deleteAll();

	/** 새 작업. insert 뒤 id가 채워진다. */
	final class NewScan {
		public Long id;
		public final Long projectId;
		public final Long requestedBy;
		public final byte[] imageHash;
		public final int promptVersion;
		public final String status;
		public final String spec;
		public final boolean cached;
		public final LocalDateTime now;

		public NewScan(Long projectId, Long requestedBy, byte[] imageHash, int promptVersion, String status,
			String spec, boolean cached, LocalDateTime now) {
			this.projectId = projectId;
			this.requestedBy = requestedBy;
			this.imageHash = imageHash;
			this.promptVersion = promptVersion;
			this.status = status;
			this.spec = spec;
			this.cached = cached;
			this.now = now;
		}
	}
}
