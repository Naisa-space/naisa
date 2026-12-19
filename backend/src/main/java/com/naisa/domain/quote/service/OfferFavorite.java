package com.naisa.domain.quote.service;

/** 로그인한 회원의 관심 표시 결과 */
public record OfferFavorite(Long offerId, boolean favorite) {
}
