package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.MemberFace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberFaceRepository extends JpaRepository<MemberFace, Long> {
    Optional<MemberFace> findByMemberId(Long memberId);
    Optional<MemberFace> findByMemberMemberCodeIgnoreCase(String memberCode);
    boolean existsByMemberId(Long memberId);
}
