package com.naisa.domain.notification.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.domain.ServiceNotification;

/** 서비스 알림. 조회와 변경은 항상 수신자 ID를 조건에 넣어 남의 알림에 닿지 않게 한다. */
@Mapper
public interface ServiceNotificationRepository {

	@Select("SELECT COUNT(*) > 0 FROM service_notification "
		+ "WHERE recipient_id = #{recipientId} AND type = #{type} AND event_key = #{eventKey}")
	boolean exists(@Param("recipientId") Long recipientId, @Param("type") NotificationType type,
		@Param("eventKey") String eventKey);

	/** 같은 사건이 이미 저장됐으면 0행이다(UK). 겹친 저장이 업무 트랜잭션을 실패시키지 않게 IGNORE로 넣는다. */
	@Insert("""
		INSERT IGNORE INTO service_notification (recipient_id, type, event_key, body, screen, project_id, request_id, offer_id,
			match_id, created_at)
		VALUES (#{row.recipientId}, #{row.type}, #{row.eventKey}, #{row.body}, #{row.target.screen}, #{row.target.projectId},
			#{row.target.requestId}, #{row.target.offerId}, #{row.target.matchId}, #{row.now})
		""")
	@Options(useGeneratedKeys = true, keyProperty = "row.id", keyColumn = "id")
	int insert(@Param("row") NewNotification row);

	/** {@link ServiceNotification}의 항목 순서와 같아야 한다. */
	String COLUMNS = "id, type, body, screen, project_id, request_id, offer_id, match_id, created_at, read_at";

	/** before보다 먼저 온 알림을 최근 순으로. before가 null이면 처음부터 */
	@Select("<script>SELECT " + COLUMNS + """
		 FROM service_notification WHERE recipient_id = #{recipientId}
		<if test="unreadOnly">AND read_at IS NULL</if>
		<if test="before != null">AND id &lt; #{before}</if>
		ORDER BY id DESC LIMIT #{limit}
		</script>
		""")
	List<ServiceNotification> findAll(@Param("recipientId") Long recipientId, @Param("unreadOnly") boolean unreadOnly,
		@Param("before") Long before, @Param("limit") int limit);

	@Select("SELECT COUNT(*) FROM service_notification WHERE recipient_id = #{recipientId} AND read_at IS NULL")
	long countUnread(Long recipientId);

	@Select("SELECT COUNT(*) > 0 FROM service_notification WHERE id = #{id} AND recipient_id = #{recipientId}")
	boolean existsOf(@Param("recipientId") Long recipientId, @Param("id") Long id);

	/** 처음 읽은 시각을 남긴다. 이미 읽었거나 남의 알림이면 0행이다. */
	@Update("UPDATE service_notification SET read_at = #{now} "
		+ "WHERE id = #{id} AND recipient_id = #{recipientId} AND read_at IS NULL")
	int read(@Param("recipientId") Long recipientId, @Param("id") Long id, @Param("now") LocalDateTime now);

	@Update("UPDATE service_notification SET read_at = #{now} "
		+ "WHERE recipient_id = #{recipientId} AND id <= #{upToId} AND read_at IS NULL")
	int readUpTo(@Param("recipientId") Long recipientId, @Param("upToId") Long upToId, @Param("now") LocalDateTime now);

	/** 새 알림. 넣은 뒤 {@code id}가 채워진다. */
	final class NewNotification {
		public Long id;
		public Long recipientId;
		public NotificationType type;
		public String eventKey;
		public String body;
		public NotificationTarget target;
		public LocalDateTime now;
	}
}
