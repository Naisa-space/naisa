package com.naisa.domain.review.service;

import java.util.List;

import com.naisa.domain.partner.service.PartnerDirectoryService.PublicCompany;
import com.naisa.domain.review.domain.CompanyRating;

/** 로그인한 회원이 보는 업체 프로필. 대표자·연락처·사업자등록번호·사업장 주소는 담지 않는다. */
public record CompanyProfileView(Long id, String name, String introduction, List<String> regions, List<String> moveTypes,
	List<String> serviceOptions, Double rating, long reviewCount) {

	static CompanyProfileView of(PublicCompany company, CompanyRating rating) {
		return new CompanyProfileView(company.id(), company.name(), company.introduction(), company.regions(),
			company.moveTypes(), company.serviceOptions(), rating.average(), rating.reviewCount());
	}
}
