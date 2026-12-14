package com.libraryos.membership.service;

import com.libraryos.membership.domain.Member;
import com.libraryos.membership.domain.Membership;
import com.libraryos.membership.repository.MemberRepository;
import com.libraryos.membership.repository.MembershipRepository;
import com.libraryos.shared.port.MemberProvisioningPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class MemberProvisioningImpl implements MemberProvisioningPort {

    private final MemberRepository memberRepository;
    private final MembershipRepository membershipRepository;

    public MemberProvisioningImpl(MemberRepository memberRepository, MembershipRepository membershipRepository) {
        this.memberRepository = memberRepository;
        this.membershipRepository = membershipRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void createPendingOrActiveMember(UUID userId, UUID institutionId, UUID branchId, String memberType, boolean activeImmediately) {
        String codePrefix = switch (memberType.toUpperCase()) {
            case "FACULTY" -> "FAC";
            case "STAFF" -> "STF";
            case "EXTERNAL" -> "EXT";
            default -> "STU";
        };
        Member m = new Member();
        m.setUserId(userId);
        m.setInstitutionId(institutionId);
        m.setBranchId(branchId);
        m.setMemberType(memberType.toUpperCase());
        m.setMemberCode(codePrefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        m.setQrToken("LIBQR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        m.setStatus(activeImmediately ? "ACTIVE" : "PENDING");
        Member saved = memberRepository.save(m);

        if (activeImmediately) {
            Membership ms = new Membership();
            ms.setMemberId(saved.getId());
            ms.setPlanName(memberType.toUpperCase() + "_ANNUAL");
            ms.setStartDate(LocalDate.now());
            ms.setEndDate(LocalDate.now().plusYears(1));
            ms.setStatus("ACTIVE");
            membershipRepository.save(ms);
        }
    }
}
