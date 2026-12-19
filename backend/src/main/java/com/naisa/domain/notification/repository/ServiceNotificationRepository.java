package com.naisa.domain.notification.repository;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;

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
