package com.naisa.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.notification.domain.NotificationTarget;
import com.naisa.domain.notification.domain.NotificationType;
import com.naisa.domain.notification.service.NotificationService;
import com.naisa.domain.user.domain.AppUser;
import com.naisa.domain.user.repository.AppUserRepository;

/** 알림 저장: 수신자마다 한 행, 같은 사건은 한 번 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationServiceTest {

	@Autowired NotificationService service;
	@Autowired AppUserRepository userRepository;
	@Autowired JdbcTemplate jdbcTemplate;

	@Test
	void storesOneRowPerRecipientAndEvent() {
		Long first = user();
		Long second = user();
		for (Long recipient : new Long[] { first, first, second }) {
			service.send(recipient, NotificationType.OFFER_RECEIVED, "offer:1", NotificationTarget.offer(1L, 2L, 3L), "본문");
		}
		service.send(first, NotificationType.OFFER_EXPIRED, "offer:1", NotificationTarget.partnerOffer(3L), "본문");
		service.send(first, NotificationType.OFFER_RECEIVED, "offer:2", NotificationTarget.offer(1L, 2L, 4L), "본문");
		assertThat(count(first)).isEqualTo(3);
		assertThat(count(second)).isEqualTo(1);
	}

	@Test
	void keepsTheFirstMessageOfAnEvent() {
		Long user = user();
		service.send(user, NotificationType.MOVE_REMINDER, "match:1", NotificationTarget.match(1L, 1L), "본문");
		service.send(user, NotificationType.MOVE_REMINDER, "match:1", NotificationTarget.match(1L, 1L), "다른 본문");
		assertThat(count(user)).isEqualTo(1);
	}

	private int count(Long recipient) {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM service_notification WHERE recipient_id = ?", Integer.class,
			recipient);
	}

	private Long user() {
		return userRepository.save(new AppUser("회원", null)).getId();
	}
}
