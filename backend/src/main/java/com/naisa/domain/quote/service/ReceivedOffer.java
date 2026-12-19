package com.naisa.domain.quote.service;

import com.naisa.domain.quote.domain.QuoteOffer;

/** 받은 견적 하나를 읽은 내부 값. 응답은 공개할 항목만 골라 따로 만든다. */
record ReceivedOffer(QuoteOffer offer, OfferCompany company, OfferContent content, boolean favorite) {
}
