package com.naisa.domain.member.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naisa.domain.member.domain.InviteLink;
import com.naisa.domain.member.domain.MemberAccessChanged;
import com.naisa.domain.member.domain.MemberDetails;
import com.naisa.domain.member.repository.MemberRepository;
import com.naisa.domain.project.domain.ProjectRole;
import com.naisa.domain.project.repository.ProjectDetails;
import com.naisa.domain.project.service.ProjectService;
import com.naisa.global.exception.BusinessException;
import com.naisa.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/** 참여자 목록과 권한. 목록은 참여자 누구나 보고, 역할 변경과 내보내기는 소유자만 한다. */
@Service
@RequiredArgsConstructor
public class MemberService {

	private final ProjectService projectService;
	private final MemberRepository memberRepository;
	private final ApplicationEventPublisher events;

	/** 소유자가 맨 앞이고, 나머지는 참여한 순서다. */
	@Transactional(readOnly = true)
	public List<MemberDetails> getMembers(Long projectId, Long userId) {
		ProjectDetails project = projectService.getProject(projectId, userId);
		List<MemberDetails> members = new ArrayList<>();
		members.add(new MemberDetails(project.ownerId(), project.ownerDisplayName(), ProjectRole.OWNER, null));
		members.addAll(memberRepository.findAll(projectId));
		return members;
	}

	@Transactional
	public List<MemberDetails> changeRole(Long projectId, Long userId, Long targetId, ProjectRole role) {
		ProjectDetails project = projectService.getProject(projectId, userId);
		if (project.role() != ProjectRole.OWNER) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "소유자만 역할을 바꿀 수 있습니다.");
		}
		if (targetId.equals(project.ownerId())) {
			throw new BusinessException(ErrorCode.MEMBER_OWNER_FIXED);
		}
		if (memberRepository.updateRole(projectId, targetId, InviteLink.requireMemberRole(role)) != 1) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
		}
		events.publishEvent(new MemberAccessChanged(projectId));
		return getMembers(projectId, userId);
	}

	/** 소유자는 누구든 내보낼 수 있고, 참여자는 자기 자신만 뺄 수 있다(나가기). */
	@Transactional
	public void remove(Long projectId, Long userId, Long targetId) {
		ProjectDetails project = projectService.getProject(projectId, userId);
		if (targetId.equals(project.ownerId())) {
			throw new BusinessException(ErrorCode.MEMBER_OWNER_FIXED);
		}
		if (project.role() != ProjectRole.OWNER && !targetId.equals(userId)) {
			throw new BusinessException(ErrorCode.PROJECT_FORBIDDEN, "소유자만 다른 참여자를 내보낼 수 있습니다.");
		}
		if (memberRepository.delete(projectId, targetId) != 1) {
			throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
		}
		events.publishEvent(new MemberAccessChanged(projectId));
	}
}
