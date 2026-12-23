package com.naisa.domain.inquiry.repository;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InquiryPhotoRepository {

	@Insert("INSERT INTO inquiry_photo (inquiry_id, object_key) VALUES (#{inquiryId}, #{key})")
	int insert(@Param("inquiryId") Long inquiryId, @Param("key") String key);

	@Select("SELECT id FROM inquiry_photo WHERE inquiry_id = #{inquiryId} ORDER BY id")
	List<Photo> list(Long inquiryId);

	@Select("SELECT object_key FROM inquiry_photo WHERE inquiry_id = #{inquiryId} AND id = #{photoId}")
	Optional<String> findKey(@Param("inquiryId") Long inquiryId, @Param("photoId") Long photoId);

	record Photo(Long id) {
	}
}
