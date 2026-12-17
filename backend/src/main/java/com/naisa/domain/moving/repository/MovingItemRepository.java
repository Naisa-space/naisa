package com.naisa.domain.moving.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.naisa.domain.moving.domain.MovingItem;

@Mapper
public interface MovingItemRepository {

	@Insert("""
		INSERT IGNORE INTO moving_item (
			project_id, source_type, source_furniture_id, source_furniture_kind, item_kind,
			name, room_id, room_name, quantity, width_mm, depth_mm, height_mm, included,
			created_by, created_at, updated_at
		) VALUES (
			#{projectId}, 'OWNED_FURNITURE', #{sourceFurnitureId}, #{sourceFurnitureKind}, 'FURNITURE',
			#{name}, #{roomId}, #{roomName}, 1, #{widthMm}, #{depthMm}, #{heightMm}, TRUE,
			#{createdBy}, #{now}, #{now}
		)
		""")
	int insertOwnedIfAbsent(@Param("projectId") Long projectId,
		@Param("sourceFurnitureId") String sourceFurnitureId,
		@Param("sourceFurnitureKind") String sourceFurnitureKind,
		@Param("name") String name,
		@Param("roomId") String roomId,
		@Param("roomName") String roomName,
		@Param("widthMm") BigDecimal widthMm,
		@Param("depthMm") BigDecimal depthMm,
		@Param("heightMm") BigDecimal heightMm,
		@Param("createdBy") Long createdBy,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_item
		SET included = #{included}, updated_at = #{now}
		WHERE id = #{itemId} AND project_id = #{projectId} AND deleted_at IS NULL
		""")
	int updateIncluded(@Param("projectId") Long projectId, @Param("itemId") Long itemId,
		@Param("included") boolean included, @Param("now") LocalDateTime now);

	@Insert("""
		INSERT INTO moving_item (
			project_id, source_type, source_furniture_id, source_furniture_kind, item_kind,
			name, room_id, room_name, quantity, width_mm, depth_mm, height_mm, included,
			created_by, created_at, updated_at
		) VALUES (
			#{projectId}, 'MANUAL', NULL, NULL, #{kind},
			#{name}, #{roomId}, #{roomName}, #{quantity}, #{widthMm}, #{depthMm}, #{heightMm}, TRUE,
			#{createdBy}, #{now}, #{now}
		)
		""")
	int insertManual(@Param("projectId") Long projectId, @Param("kind") String kind,
		@Param("name") String name, @Param("roomId") String roomId, @Param("roomName") String roomName,
		@Param("quantity") int quantity, @Param("widthMm") BigDecimal widthMm,
		@Param("depthMm") BigDecimal depthMm, @Param("heightMm") BigDecimal heightMm,
		@Param("createdBy") Long createdBy, @Param("now") LocalDateTime now);

	@Select("""
		SELECT id, project_id, source_type AS source, source_furniture_id, source_furniture_kind,
		       item_kind AS kind, name, room_id, room_name, quantity,
		       width_mm, depth_mm, height_mm, included, created_by, created_at, updated_at
		FROM moving_item
		WHERE id = #{itemId} AND project_id = #{projectId} AND deleted_at IS NULL
		""")
	Optional<MovingItem> find(@Param("projectId") Long projectId, @Param("itemId") Long itemId);

	@Select("""
		SELECT id, project_id, source_type AS source, source_furniture_id, source_furniture_kind,
		       item_kind AS kind, name, room_id, room_name, quantity,
		       width_mm, depth_mm, height_mm, included, created_by, created_at, updated_at
		FROM moving_item
		WHERE project_id = #{projectId} AND deleted_at IS NULL
		ORDER BY id
		""")
	List<MovingItem> findAll(@Param("projectId") Long projectId);

	@Update("""
		UPDATE moving_item
		SET item_kind = #{kind}, name = #{name}, room_id = #{roomId}, room_name = #{roomName},
		    quantity = #{quantity}, width_mm = #{widthMm}, depth_mm = #{depthMm}, height_mm = #{heightMm},
		    updated_at = #{now}
		WHERE id = #{itemId} AND project_id = #{projectId} AND deleted_at IS NULL
		""")
	int updateDetails(@Param("projectId") Long projectId, @Param("itemId") Long itemId,
		@Param("kind") String kind, @Param("name") String name,
		@Param("roomId") String roomId, @Param("roomName") String roomName,
		@Param("quantity") int quantity, @Param("widthMm") BigDecimal widthMm,
		@Param("depthMm") BigDecimal depthMm, @Param("heightMm") BigDecimal heightMm,
		@Param("now") LocalDateTime now);

	@Update("""
		UPDATE moving_item SET deleted_at = #{now}, updated_at = #{now}
		WHERE id = #{itemId} AND project_id = #{projectId} AND deleted_at IS NULL
		""")
	int softDelete(@Param("projectId") Long projectId, @Param("itemId") Long itemId,
		@Param("now") LocalDateTime now);
}
