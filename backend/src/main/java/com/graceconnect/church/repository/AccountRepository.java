package com.graceconnect.church.repository;

import com.graceconnect.church.model.Account;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    
    Page<Account> findByType(String type, Pageable pageable);
    
    List<Account> findByDateBetween(LocalDate startDate, LocalDate endDate);

    List<Account> findByType(String type);

    List<Account> findByTypeAndDateBetween(String type, LocalDate startDate, LocalDate endDate);

    @Query("SELECT COALESCE(a.fund, ''), UPPER(a.type), COALESCE(SUM(a.amount), 0.0) " +
           "FROM Account a GROUP BY COALESCE(a.fund, ''), UPPER(a.type)")
    List<Object[]> sumAmountGroupedByFundAndType();

    @Query("SELECT YEAR(a.date), MONTH(a.date), UPPER(a.type), COALESCE(SUM(a.amount), 0.0) " +
           "FROM Account a WHERE a.date BETWEEN :startDate AND :endDate " +
           "GROUP BY YEAR(a.date), MONTH(a.date), UPPER(a.type)")
    List<Object[]> sumMonthlyAmountGroupedByTypeBetween(@Param("startDate") LocalDate startDate,
                                                        @Param("endDate") LocalDate endDate);
}
