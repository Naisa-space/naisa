package com.naisa.domain.user.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;

@Mapper
public interface RefreshTokenRepository {

	@Insert("""
		INSERT INTO auth_refresh_token (user_id, token_hash, expires_at, created_at)
		VALUES (#{userId}, #{tokenHash}, #{expiresAt}, #{createdAt})
		""")
	int insert(@Param("userId") Long userId, @Param("tokenHash") String tokenHash,
		@Param("expiresAt") LocalDateTime expiresAt, @Param("createdAt") LocalDateTime createdAt);

	@Select("""
		SELECT COUNT(*) FROM auth_refresh_token
		WHERE user_id = #{userId} AND token_hash = #{tokenHash}
		  AND revoked_at IS NULL AND expires_at > #{now}
		""")
	boolean isActive(@Param("userId") Long userId, @Param("tokenHash") String tokenHash,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE auth_refresh_token SET revoked_at = #{now}
		WHERE user_id = #{userId} AND token_hash = #{tokenHash}
		  AND revoked_at IS NULL AND expires_at > #{now}
		""")
	int revokeActive(@Param("userId") Long userId, @Param("tokenHash") String tokenHash,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE auth_refresh_token SET revoked_at = #{now}
		WHERE token_hash = #{tokenHash} AND revoked_at IS NULL
		""")
	int revokeByHash(@Param("tokenHash") String tokenHash, @Param("now") LocalDateTime now);

	@Delete("DELETE FROM auth_refresh_token")
	int deleteAll();
}
