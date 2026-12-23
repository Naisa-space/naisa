package com.naisa.domain.user.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.domain.OAuthIdentity;
import com.naisa.domain.user.domain.OAuthProvider;

@Mapper
public interface OAuthIdentityRepository {

	@Select("""
		SELECT u.id, u.email, u.display_name, u.signup_completed, u.password_hash, u.created_at, u.updated_at, u.withdrawn_at
		FROM oauth_identity AS oi
		JOIN app_user AS u ON u.id = oi.user_id
		WHERE oi.provider = #{provider} AND oi.subject = #{subject}
		""")
	Optional<AppUser> findUserByProviderAndSubject(
		@Param("provider") OAuthProvider provider, @Param("subject") String subject);

	@Insert("""
		INSERT INTO oauth_identity (user_id, provider, subject, created_at, updated_at)
		VALUES (#{identity.userId}, #{identity.provider}, #{identity.subject}, #{now}, #{now})
		""")
	int insert(@Param("identity") OAuthIdentity identity, @Param("now") LocalDateTime now);

	@Select("SELECT COUNT(*) FROM oauth_identity")
	long count();

	@Delete("DELETE FROM oauth_identity")
	int deleteAll();
}
