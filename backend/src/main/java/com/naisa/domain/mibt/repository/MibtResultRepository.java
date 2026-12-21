package com.naisa.domain.mibt.repository;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.mibt.domain.MibtResult;

@Mapper
public interface MibtResultRepository {
	@Insert("""
		INSERT INTO mibt_result
			(user_id, mode, result_type, tied_types, nearby_types, question_version, scoring_version, completed_at, test_version, type_version, scores_json)
		VALUES
			(#{userId}, #{mode}, #{resultType}, #{tiedTypes}, #{nearbyTypes}, #{questionVersion}, #{scoringVersion}, #{completedAt}, #{testVersion}, #{typeVersion}, #{scoresJson})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	int insert(MibtResult result);

	@Select("""
		SELECT id, user_id, mode, result_type, tied_types, nearby_types, question_version, scoring_version, completed_at, test_version, type_version, scores_json
		FROM mibt_result WHERE id = #{id}
		""")
	Optional<MibtResult> findById(Long id);

	@Select("""
		SELECT id, user_id, mode, result_type, tied_types, nearby_types, question_version, scoring_version, completed_at, test_version, type_version, scores_json
		FROM mibt_result WHERE user_id = #{userId}
		ORDER BY completed_at DESC, id DESC
		""")
	List<MibtResult> findAllByUserId(Long userId);

	@Select("""
		SELECT id, user_id, mode, result_type, tied_types, nearby_types, question_version, scoring_version, completed_at, test_version, type_version, scores_json
		FROM mibt_result WHERE id = #{resultId} AND user_id = #{userId}
		""")
	Optional<MibtResult> findOwned(@Param("resultId") Long resultId, @Param("userId") Long userId);

	@Delete("DELETE FROM mibt_result")
	int deleteAll();
}
