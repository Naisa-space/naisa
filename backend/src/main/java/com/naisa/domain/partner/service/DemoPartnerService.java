package com.naisa.domain.partner.service;

import com.naisa.domain.partner.repository.DemoPartnerRepository;
import com.naisa.global.config.DemoMode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@DemoMode
@RequiredArgsConstructor
public class DemoPartnerService {
	private final DemoPartnerRepository repository;

	@Transactional
	public void initialize(Long managerId, String name) {
		if (repository.findCompany(managerId) != null) return;
		repository.insert(managerId, name);
		Long id = repository.findCompany(managerId);
		repository.region(id, "SEOUL");
		repository.region(id, "GYEONGGI");
		repository.service(id);
	}
}
