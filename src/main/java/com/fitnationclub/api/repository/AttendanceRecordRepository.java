package com.fitnationclub.api.repository;

import com.fitnationclub.api.entity.AttendanceRecord;
import com.fitnationclub.api.entity.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    Optional<AttendanceRecord> findByMemberIdAndAttendanceDate(Long memberId, LocalDate date);

    @Query("""
        SELECT a FROM AttendanceRecord a
        JOIN FETCH a.member m
        WHERE m.id = :memberId
        ORDER BY a.attendanceDate DESC, a.checkInTime DESC
    """)
    List<AttendanceRecord> findRecentByMemberId(@Param("memberId") Long memberId);

    List<AttendanceRecord> findTop10ByMemberIdOrderByAttendanceDateDesc(Long memberId);

    long countByMemberIdAndStatusInAndAttendanceDateBetween(
        Long memberId,
        Collection<AttendanceStatus> statuses,
        LocalDate start,
        LocalDate end
    );

    long countByMemberIdAndStatusIn(Long memberId, Collection<AttendanceStatus> statuses);

    @Query("SELECT AVG(a.durationMinutes) FROM AttendanceRecord a WHERE a.member.id = :memberId AND a.durationMinutes IS NOT NULL")
    Double avgDurationMinutesForMember(@Param("memberId") Long memberId);

    long countByAttendanceDateAndStatusIn(LocalDate date, Collection<AttendanceStatus> statuses);

    long countByAttendanceDateBetweenAndStatusIn(
        LocalDate start,
        LocalDate end,
        Collection<AttendanceStatus> statuses
    );

    @Query("""
        SELECT a FROM AttendanceRecord a
        JOIN FETCH a.member m
        WHERE a.attendanceDate BETWEEN :start AND :end
          AND (:search IS NULL OR :search = '' OR
               LOWER(m.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(m.memberCode) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY a.attendanceDate DESC, a.checkInTime DESC
    """)
    List<AttendanceRecord> findFiltered(
        @Param("start") LocalDate start,
        @Param("end") LocalDate end,
        @Param("search") String search
    );

    @Query("""
        SELECT a FROM AttendanceRecord a
        JOIN FETCH a.member m
        ORDER BY a.attendanceDate DESC, a.checkInTime DESC
    """)
    List<AttendanceRecord> findAllOrdered();

    @Query("""
        SELECT a FROM AttendanceRecord a
        JOIN FETCH a.member m
        WHERE a.status <> 'ABSENT'
        ORDER BY a.attendanceDate DESC, COALESCE(a.checkOutTime, a.checkInTime) DESC
    """)
    List<AttendanceRecord> findRecentActiveActivity();

    List<AttendanceRecord> findByAttendanceDateBetween(LocalDate start, LocalDate end);
}
