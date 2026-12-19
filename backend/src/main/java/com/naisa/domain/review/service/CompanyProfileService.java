package com.naisa.domain.review.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.partner.service.PartnerDirectoryService;
import com.naisa.domain.review.repository.CompanyReviewRepository;

import lombok.RequiredArgsConstructor;

/** 회원에게 공개하는 업체 프로필과 리뷰. 승인된 업체만 보이고, 이용 정지·휴업 중에도 받은 리뷰는 남는다. */
@Service
@RequiredArgsConstructor
public class CompanyProfileService {

	private final PartnerDirectoryService directoryService;
	private final CompanyRatingService ratingService;
	private final CompanyReviewRepository reviewRepository;

	@Transactional(readOnly = true)
	public CompanyProfileView get(Long companyId) {
		return CompanyProfileView.of(directoryService.requirePublic(companyId), ratingService.find(companyId));
	}

	/** 최근에 쓴 순 */
	@Transactional(readOnly = true)
	public ReviewPage reviews(Long companyId, int page, int size) {
		directoryService.requirePublic(companyId);
		return ReviewPage.of(reviewRepository.findOfCompany(companyId, null, size, (long) page * size).stream()
			.map(ReviewView::of).toList(), page, size, reviewRepository.countOfCompany(companyId, null));
	}
}
