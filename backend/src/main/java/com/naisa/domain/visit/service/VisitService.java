package com.naisa.domain.visit.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.visit.repository.VisitRepository;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/**
 * 방문자 통계(#177). 화면이 하루 한 번 방문을 알리면 날짜별로 한 번만 남기고, 하루가 끝나면 전날 값을 집계해 저장한다.
 * 날짜는 모두 한국 날짜다. 방문자 키는 해시만 저장해 원래 값(브라우저 ID·회원 번호)으로 되돌릴 수 없다.
 */
@Slf4j
@Service
public class VisitService {

	public static final ZoneId KST = ZoneId.of("Asia/Seoul");
	/** 서버가 꺼져 놓친 집계를 다음 실행 때 채우는 범위 */
	static final int CATCH_UP_DAYS = 7;
	/** 날짜별 원본 방문 기록을 남기는 기간. 집계는 지우지 않는다. */
	static final int VISIT_RETENTION_DAYS = 90;
	private static final int MAX_RANGE_DAYS = 366;

	private final VisitRepository visits;
	private final Clock clock;

	@Autowired
	public VisitService(VisitRepository visits) {
		this(visits, Clock.systemUTC());
	}

	VisitService(VisitRepository visits, Clock clock) {
		this.visits = visits;
		this.clock = clock;
	}

	/** 로그인했으면 회원 번호로, 아니면 브라우저 방문자 ID로 센다. 같은 날 같은 방문자는 한 번만 남는다. */
	public void record(String visitorId, Long userId) {
		LocalDate today = today();
		String hash = hash(userId != null ? "user:" + userId : "anon:" + visitorId);
		LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneOffset.UTC));
		try {
			visits.insertVisitor(hash, today, now);
		}
		catch (DuplicateKeyException alreadyCounted) {
			// 전에 온 방문자다.
		}
		try {
			visits.insertVisit(today, hash, userId != null, now);
		}
		catch (DuplicateKeyException alreadyCounted) {
			// 오늘 이미 셌다.
		}
	}

	/** 한국 시간 0시 5분에 전날과, 서버가 꺼져 놓친 최근 날짜를 집계하고 오래된 원본 방문 기록을 지운다. */
	@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Seoul")
	public void aggregateDaily() {
		LocalDate yesterday = today().minusDays(1);
		LocalDate from = yesterday.minusDays(CATCH_UP_DAYS - 1);
		Set<LocalDate> done = new HashSet<>(visits.findStatDates(from, yesterday));
		for (LocalDate date = from; !date.isAfter(yesterday); date = date.plusDays(1)) {
			// 전날은 늦게 들어온 방문까지 담도록 다시 집계한다.
			if (!done.contains(date) || date.equals(yesterday)) {
				DailyVisitStat stat = aggregate(date);
				log.info("방문자 집계 {}: 방문 {}명(회원 {}명), 신규 {}명, 누적 {}명, 가입 {}명, 누적 회원 {}명", date,
					stat.visitorCount(), stat.memberVisitorCount(), stat.newVisitorCount(),
					stat.cumulativeVisitorCount(), stat.signupCount(), stat.cumulativeUserCount());
			}
		}
		int removed = visits.deleteVisitsBefore(today().minusDays(VISIT_RETENTION_DAYS));
		if (removed > 0) {
			log.info("{}일이 지난 방문 기록 {}건을 지웠습니다.", VISIT_RETENTION_DAYS, removed);
		}
	}

	/** 그날 값을 다시 세어 저장한다. 여러 번 불러도 한 줄만 남는다. */
	@Transactional
	public DailyVisitStat aggregate(LocalDate date) {
		LocalDateTime end = startOfDay(date.plusDays(1));
		DailyVisitStat stat = new DailyVisitStat(date, visits.countVisitors(date), visits.countMemberVisitors(date),
			visits.countNewVisitors(date), visits.countVisitorsUntil(date),
			visits.countSignups(startOfDay(date), end), visits.countUsersBefore(end));
		visits.deleteStat(stat);
		visits.insertStat(stat, LocalDateTime.now(clock.withZone(ZoneOffset.UTC)));
		return stat;
	}

	/** from·to는 양 끝을 포함한다. 비우면 오늘까지 30일이다. */
	@Transactional(readOnly = true)
	public VisitStats stats(LocalDate from, LocalDate to) {
		LocalDate today = today();
		LocalDate end = to == null ? today : to;
		LocalDate start = from == null ? end.minusDays(29) : from;
		if (start.isAfter(end) || start.plusDays(MAX_RANGE_DAYS).isBefore(end)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT, "기간은 시작이 끝보다 늦지 않고 366일 이내여야 합니다.");
		}
		List<DailyVisitStat> days = visits.findStats(start, end);
		LocalDateTime todayStart = startOfDay(today);
		LocalDateTime tomorrowStart = startOfDay(today.plusDays(1));
		VisitStats.Today live = new VisitStats.Today(today, visits.countVisitors(today),
			visits.countMemberVisitors(today), visits.countNewVisitors(today), visits.countVisitorsUntil(today),
			visits.countSignups(todayStart, tomorrowStart), visits.countUsersBefore(tomorrowStart));
		return new VisitStats(days, live);
	}

	LocalDate today() {
		return LocalDate.now(clock.withZone(KST));
	}

	private static LocalDateTime startOfDay(LocalDate date) {
		return date.atStartOfDay(KST).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
	}

	private static String hash(String key) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException(impossible);
		}
	}
}
