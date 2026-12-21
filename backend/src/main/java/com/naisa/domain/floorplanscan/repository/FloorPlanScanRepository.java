package com.naisa.domain.floorplanscan.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.floorplanscan.domain.FloorPlanScan;

/**
 * 평면도 인식 작업(floor_plan_scan). 상태는 PENDING → PROCESSING → DONE·FAILED로만 간다.
 * 바꿀 때 지금 상태를 조건에 넣어, 늦게 끝난 작업이 이미 정리된 작업을 되살리지 못하게 한다.
 */
@Mapper
public interface FloorPlanScanRepository {

	String COLUMNS = """
		id, project_id, requested_by, status, layout, error_message, cached, attempts, input_tokens, output_tokens,
		latency_ms, created_at, updated_at
		""";

	@Insert("""
		INSERT INTO floor_plan_scan (project_id, requested_by, image_hash, prompt_version, status, layout, cached,
			created_at, updated_at)
		VALUES (#{scan.projectId}, #{scan.requestedBy}, #{scan.imageHash}, #{scan.promptVersion}, #{scan.status},
			#{scan.layout}, #{scan.cached}, #{scan.now}, #{scan.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "scan.id", keyColumn = "id")
	int insert(@Param("scan") NewScan scan);

	@Select("SELECT " + COLUMNS + " FROM floor_plan_scan WHERE id = #{id} AND project_id = #{projectId}")
	Optional<FloorPlanScan> find(@Param("id") Long id, @Param("projectId") Long projectId);

	/** 같은 이미지·같은 지시문으로 끝난 가장 최근 결과. 다른 프로젝트의 결과도 쓴다(이미지는 남기지 않고 구조만 같다). */
	@Select("""
		SELECT layout FROM floor_plan_scan
		WHERE image_hash = #{hash} AND prompt_version = #{version} AND status = 'DONE'
		ORDER BY id DESC LIMIT 1
		""")
	Optional<String> findCachedLayout(@Param("hash") byte[] hash, @Param("version") int version);

	/**
	 * 한도에 세는 호출: 이 시각 뒤에 만든, 재사용하지 않은 작업.
	 * 대기 중인 작업은 예약으로 세고, AI를 한 번도 부르지 않고 실패한 작업(대기열 거절, 시작 전 정리)은 빼 준다.
	 */
	@Select("""
		SELECT COUNT(*) FROM floor_plan_scan
		WHERE requested_by = #{userId} AND created_at >= #{since} AND cached = FALSE
			AND NOT (status = 'FAILED' AND attempts = 0)
		""")
	int countCallsSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

	@Update("""
		UPDATE floor_plan_scan SET status = 'PROCESSING', updated_at = #{now}
		WHERE id = #{id} AND status = 'PENDING'
		""")
	int start(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE floor_plan_scan SET attempts = #{attempts}, updated_at = #{now}
		WHERE id = #{id} AND status = 'PROCESSING'
		""")
	int recordAttempt(@Param("id") Long id, @Param("attempts") int attempts, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE floor_plan_scan SET status = 'DONE', layout = #{layout}, attempts = #{attempts},
			input_tokens = #{inputTokens}, output_tokens = #{outputTokens}, latency_ms = #{latencyMs}, updated_at = #{now}
		WHERE id = #{id} AND status = 'PROCESSING'
		""")
	int complete(@Param("id") Long id, @Param("layout") String layout, @Param("attempts") int attempts,
		@Param("inputTokens") int inputTokens, @Param("outputTokens") int outputTokens,
		@Param("latencyMs") int latencyMs, @Param("now") LocalDateTime now);

	@Update("""
		UPDATE floor_plan_scan SET status = 'FAILED', error_message = #{message}, updated_at = #{now}
		WHERE id = #{id} AND status IN ('PENDING', 'PROCESSING')
		""")
	int fail(@Param("id") Long id, @Param("message") String message, @Param("now") LocalDateTime now);

	/** AI를 부른 뒤의 실패. 쓴 토큰과 걸린 시간도 남긴다. */
	@Update("""
		UPDATE floor_plan_scan SET status = 'FAILED', error_message = #{message}, input_tokens = #{inputTokens},
			output_tokens = #{outputTokens}, latency_ms = #{latencyMs}, updated_at = #{now}
		WHERE id = #{id} AND status = 'PROCESSING'
		""")
	int failAfterCalls(@Param("id") Long id, @Param("message") String message, @Param("inputTokens") int inputTokens,
		@Param("outputTokens") int outputTokens, @Param("latencyMs") int latencyMs, @Param("now") LocalDateTime now);

	/** 한도 검사와 예약을 사용자 단위로 줄 세운다. 같은 사용자의 동시 요청은 여기서 차례를 기다린다. */
	@Select("SELECT id FROM app_user WHERE id = #{userId} FOR UPDATE")
	Long lockUser(@Param("userId") Long userId);

	/** 서버가 멈췄거나 다시 시작해 끝나지 못한 작업. 원본 이미지를 남기지 않아 이어서 할 수 없다. */
	@Update("""
		UPDATE floor_plan_scan SET status = 'FAILED', error_message = #{message}, updated_at = #{now}
		WHERE status IN ('PENDING', 'PROCESSING') AND updated_at < #{cutoff}
		""")
	int failStale(@Param("cutoff") LocalDateTime cutoff, @Param("message") String message,
		@Param("now") LocalDateTime now);

	@Delete("DELETE FROM floor_plan_scan")
	int deleteAll();

	/** 새 작업. insert 뒤 id가 채워진다. */
	final class NewScan {
		public Long id;
		public final Long projectId;
		public final Long requestedBy;
		public final byte[] imageHash;
		public final int promptVersion;
		public final String status;
		public final String layout;
		public final boolean cached;
		public final LocalDateTime now;

		public NewScan(Long projectId, Long requestedBy, byte[] imageHash, int promptVersion, String status,
			String layout, boolean cached, LocalDateTime now) {
			this.projectId = projectId;
			this.requestedBy = requestedBy;
			this.imageHash = imageHash;
			this.promptVersion = promptVersion;
			this.status = status;
			this.layout = layout;
			this.cached = cached;
			this.now = now;
		}
	}
}
