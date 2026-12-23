package com.naisa.domain.visit.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.naisa.domain.visit.service.DailyVisitStat;

@Mapper
public interface VisitRepository {

	@Insert("INSERT INTO site_visitor (visitor_hash, first_visit_date, created_at) VALUES (#{hash}, #{date}, #{now})")
	void insertVisitor(@Param("hash") String hash, @Param("date") LocalDate date, @Param("now") LocalDateTime now);

	@Insert("INSERT INTO site_visit (visit_date, visitor_hash, member, created_at) VALUES (#{date}, #{hash}, #{member}, #{now})")
	void insertVisit(@Param("date") LocalDate date, @Param("hash") String hash, @Param("member") boolean member,
		@Param("now") LocalDateTime now);

	@Select("SELECT COUNT(*) FROM site_visit WHERE visit_date = #{date}")
	int countVisitors(@Param("date") LocalDate date);

	@Select("SELECT COUNT(*) FROM site_visit WHERE visit_date = #{date} AND member = TRUE")
	int countMemberVisitors(@Param("date") LocalDate date);

	@Select("SELECT COUNT(*) FROM site_visitor WHERE first_visit_date = #{date}")
	int countNewVisitors(@Param("date") LocalDate date);

	@Select("SELECT COUNT(*) FROM site_visitor WHERE first_visit_date <= #{date}")
	long countVisitorsUntil(@Param("date") LocalDate date);

	/** start·end는 한국 날짜 경계를 UTC로 바꾼 값이다. */
	@Select("SELECT COUNT(*) FROM app_user WHERE created_at >= #{start} AND created_at < #{end}")
	int countSignups(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

	@Select("SELECT COUNT(*) FROM app_user WHERE created_at < #{end}")
	long countUsersBefore(@Param("end") LocalDateTime end);

	@Delete("DELETE FROM daily_visit_stat WHERE stat_date = #{stat.statDate}")
	void deleteStat(@Param("stat") DailyVisitStat stat);

	@Insert("INSERT INTO daily_visit_stat (stat_date, visitor_count, member_visitor_count, new_visitor_count,"
		+ " cumulative_visitor_count, signup_count, cumulative_user_count, created_at) VALUES (#{stat.statDate},"
		+ " #{stat.visitorCount}, #{stat.memberVisitorCount}, #{stat.newVisitorCount}, #{stat.cumulativeVisitorCount},"
		+ " #{stat.signupCount}, #{stat.cumulativeUserCount}, #{now})")
	void insertStat(@Param("stat") DailyVisitStat stat, @Param("now") LocalDateTime now);

	@Select("SELECT stat_date FROM daily_visit_stat WHERE stat_date >= #{from} AND stat_date <= #{to}")
	List<LocalDate> findStatDates(@Param("from") LocalDate from, @Param("to") LocalDate to);

	@Select("SELECT stat_date, visitor_count, member_visitor_count, new_visitor_count, cumulative_visitor_count,"
		+ " signup_count, cumulative_user_count FROM daily_visit_stat"
		+ " WHERE stat_date >= #{from} AND stat_date <= #{to} ORDER BY stat_date")
	List<DailyVisitStat> findStats(@Param("from") LocalDate from, @Param("to") LocalDate to);

	@Delete("DELETE FROM site_visit WHERE visit_date < #{before}")
	int deleteVisitsBefore(@Param("before") LocalDate before);
}
