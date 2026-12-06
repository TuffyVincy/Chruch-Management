package com.graceconnect.church.repository;

import com.graceconnect.church.model.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {
    
    @Query("SELECT m FROM Member m WHERE " +
           "LOWER(m.firstName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.lastName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.mobileNumber) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Member> searchMembers(@Param("query") String query, Pageable pageable);

    List<Member> findByFamilyId(Long familyId);

    @Query("SELECT COUNT(m), COALESCE(SUM(CASE WHEN m.dob IS NOT NULL AND MONTH(m.dob) = :month THEN 1 ELSE 0 END), 0) FROM Member m")
    List<Object[]> getMemberAndBirthdayCounts(@Param("month") int month);
}
