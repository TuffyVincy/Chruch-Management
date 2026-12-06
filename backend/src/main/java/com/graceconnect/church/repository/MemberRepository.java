package com.graceconnect.church.repository;

import com.graceconnect.church.model.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {

    @Override
    @EntityGraph(attributePaths = {"family"})
    Page<Member> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"family"})
    @Query("SELECT m FROM Member m WHERE " +
           "LOWER(m.firstName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.lastName) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.email) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(m.mobileNumber) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Member> searchMembers(@Param("query") String query, Pageable pageable);

    @EntityGraph(attributePaths = {"family"})
    Optional<Member> findWithFamilyById(Long id);

    List<Member> findByFamilyId(Long familyId);

    @Query("SELECT m FROM Member m WHERE m.family.id IN :familyIds")
    List<Member> findByFamilyIdIn(@Param("familyIds") Collection<Long> familyIds);

    @Query("SELECT m FROM Member m LEFT JOIN FETCH m.family WHERE " +
           "(m.dob IS NOT NULL AND MONTH(m.dob) = :month AND DAY(m.dob) = :day) OR " +
           "(m.marriageDate IS NOT NULL AND MONTH(m.marriageDate) = :month AND DAY(m.marriageDate) = :day)")
    List<Member> findTodaysCelebrantsWithFamily(@Param("month") int month, @Param("day") int day);

    @Query("SELECT COUNT(m), COALESCE(SUM(CASE WHEN m.dob IS NOT NULL AND MONTH(m.dob) = :month THEN 1 ELSE 0 END), 0) FROM Member m")
    List<Object[]> getMemberAndBirthdayCounts(@Param("month") int month);
}
