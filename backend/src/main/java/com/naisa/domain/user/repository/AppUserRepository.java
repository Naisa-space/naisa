package com.naisa.domain.user.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.UserAccess;
import com.naisa.domain.user.domain.UserRole;

@Mapper
public interface AppUserRepository {

 @Select("SELECT * FROM app_user WHERE demo_login_id = #{loginId}")
 Optional<AppUser> findByDemoLoginId(String loginId);

 @Update("UPDATE app_user SET demo_login_id = #{loginId}, password_hash = #{hash} WHERE id = #{id}")
 void setDemoCredentials(Long id, String loginId, String hash);

	@Select("SELECT * FROM app_user WHERE login_id = #{loginId}")
	Optional<AppUser> findByLoginId(String loginId);

	/** 아이디·비밀번호 계정의 자격증명. 아이디가 겹치면 DB 유일 제약이 막는다. */
	@Update("UPDATE app_user SET login_id = #{loginId}, password_hash = #{hash} WHERE id = #{id}")
	void setLocalCredentials(@Param("id") Long id, @Param("loginId") String loginId, @Param("hash") String hash);


	@Select("SELECT demo_login_id, login_id, id, email, display_name, signup_completed, mibt_onboarding_status, role, latest_mibt_result_id, password_hash, created_at, updated_at, withdrawn_at FROM app_user WHERE id = #{id}")
	Optional<AppUser> findById(Long id);

	@Select("SELECT signup_completed, role FROM app_user WHERE id = #{id} AND withdrawn_at IS NULL")
	Optional<UserAccess> findAccess(Long id);

	@Update("UPDATE app_user SET role = #{role}, updated_at = #{updatedAt} WHERE id = #{id} AND role = #{expected}")
	int changeRole(@Param("id") Long id,
		@Param("expected") UserRole expected,
		@Param("role") UserRole role,
		@Param("updatedAt") LocalDateTime updatedAt);

	@Select("SELECT demo_login_id, login_id, id, email, display_name, signup_completed, mibt_onboarding_status, role, latest_mibt_result_id, password_hash, created_at, updated_at, withdrawn_at FROM app_user WHERE id = #{id} FOR UPDATE")
	Optional<AppUser> findByIdForUpdate(Long id);

	@Update("UPDATE app_user SET withdrawn_at = #{now}, updated_at = #{now} WHERE id = #{id} AND withdrawn_at IS NULL")
	int withdraw(@Param("id") Long id, @Param("now") LocalDateTime now);

	@Insert("""
		INSERT INTO app_user (email, display_name, signup_completed, mibt_onboarding_status,
			latest_mibt_result_id, password_hash, created_at, updated_at)
		VALUES (#{email}, #{displayName}, #{signupCompleted}, #{mibtOnboardingStatus},
			#{latestMibtResultId}, #{passwordHash}, #{createdAt}, #{updatedAt})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "id")
	int insert(AppUser user);

	default AppUser save(AppUser user) {
		insert(user);
		return findById(user.getId()).orElseThrow();
	}

	@Update("""
		UPDATE app_user SET display_name = #{displayName}, updated_at = #{updatedAt}
		WHERE id = #{id}
		""")
	int updateProfile(AppUser user);

	@Update("""
		UPDATE app_user SET display_name = #{displayName}, signup_completed = TRUE, updated_at = #{updatedAt}
		WHERE id = #{id} AND signup_completed = FALSE
		""")
	int completeSignup(AppUser user);

	@Update("""
		UPDATE app_user
		SET mibt_onboarding_status = #{mibtOnboardingStatus},
			latest_mibt_result_id = #{latestMibtResultId}, updated_at = #{updatedAt}
		WHERE id = #{id}
		""")
	int updateMibtState(AppUser user);

	@Update("""
		UPDATE app_user
		SET mibt_onboarding_status = 'SKIPPED', updated_at = #{updatedAt}
		WHERE id = #{userId} AND mibt_onboarding_status = 'PENDING'
		""")
	int skipMibtOnboardingIfPending(Long userId, LocalDateTime updatedAt);

	@Select("SELECT COUNT(*) FROM app_user")
	long count();

	@Delete("DELETE FROM app_user")
	int deleteAll();
}
