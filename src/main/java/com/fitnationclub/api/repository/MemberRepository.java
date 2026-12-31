package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.MemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByMemberCodeIgnoreCase(String memberCode);

    @Query("""
        SELECT m FROM Member m
        JOIN FETCH m.user u
        LEFT JOIN FETCH m.face f
        WHERE LOWER(m.memberCode) = LOWER(:memberCode)
    """)
    Optional<Member> findWithUserByMemberCode(@Param("memberCode") String memberCode);

    Optional<Member> findByUserId(Long userId);

    @Query("""
        SELECT m FROM Member m
        JOIN FETCH m.user u
        LEFT JOIN FETCH m.face f
        WHERE u.id = :userId
    """)
    Optional<Member> findWithUserByUserId(@Param("userId") Long userId);

    boolean existsByMemberCodeIgnoreCase(String memberCode);

    long countByStatus(MemberStatus status);

    @Query("""
        SELECT m FROM Member m
        JOIN FETCH m.user u
        LEFT JOIN FETCH m.face f
        WHERE (:status IS NULL OR m.status = :status)
          AND (:search IS NULL OR :search = '' OR
               LOWER(m.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(m.phone) LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(m.email) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY m.createdAt DESC
    """)
    List<Member> searchMembers(
        @Param("search") String search,
        @Param("status") MemberStatus status
    );

    @Query("SELECT m.memberCode FROM Member m")
    List<String> findAllMemberCodes();
}
