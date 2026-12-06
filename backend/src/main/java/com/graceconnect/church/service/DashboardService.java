package com.graceconnect.church.service;

import com.graceconnect.church.dto.DashboardSummary;
import com.graceconnect.church.model.ActivityLog;
import com.graceconnect.church.repository.*;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class DashboardService {

    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final EventRepository eventRepository;
    private final AccountRepository accountRepository;
    private final ActivityLogRepository activityLogRepository;

    public DashboardService(FamilyRepository familyRepository, MemberRepository memberRepository,
                            EventRepository eventRepository, AccountRepository accountRepository,
                            ActivityLogRepository activityLogRepository) {
        this.familyRepository = familyRepository;
        this.memberRepository = memberRepository;
        this.eventRepository = eventRepository;
        this.accountRepository = accountRepository;
        this.activityLogRepository = activityLogRepository;
    }

    @Cacheable(value = "dashboardSummary", key = "T(java.time.LocalDate).now().toString()")
    @Transactional(readOnly = true)
    public DashboardSummary getSummary() {
        long totalFamilies = familyRepository.count();

        LocalDate today = LocalDate.now();

        // Total members and birthdays in current month in a single SQL aggregate
        long totalMembers = 0L;
        long upcomingBirthdays = 0L;
        List<Object[]> memberCounts = memberRepository.getMemberAndBirthdayCounts(today.getMonthValue());
        if (memberCounts != null && !memberCounts.isEmpty()) {
            Object[] row = memberCounts.get(0);
            if (row != null && row.length >= 2) {
                totalMembers = row[0] != null ? ((Number) row[0]).longValue() : 0L;
                upcomingBirthdays = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            }
        }

        // Upcoming events count without hydrating entities
        long upcomingEvents = eventRepository.countByDateGreaterThanEqual(today);

        // Pre-seed all allowed fund balances and aggregate totals + per-fund sums in 1 grouped SQL query
        List<String> allowedFunds = Arrays.asList(
            "Sunday Worship Offering",
            "General Fund",
            "Missions & Outreach",
            "Building Maintenance",
            "Charity & Welfare"
        );
        Map<String, Double> fundBalances = new HashMap<>();
        Map<String, String> fundKeyByLower = new HashMap<>();
        for (String fund : allowedFunds) {
            fundBalances.put(fund, 0.0);
            fundKeyByLower.put(fund.toLowerCase(Locale.ROOT), fund);
        }

        double income = 0.0;
        double expense = 0.0;
        List<Object[]> fundAndTypeSums = accountRepository.sumAmountGroupedByFundAndType();
        if (fundAndTypeSums != null) {
            for (Object[] row : fundAndTypeSums) {
                if (row == null || row.length < 3) {
                    continue;
                }
                String fundRaw = row[0] != null ? row[0].toString() : "";
                String type = row[1] != null ? row[1].toString().toUpperCase(Locale.ROOT) : "";
                double total = row[2] != null ? ((Number) row[2]).doubleValue() : 0.0;

                if ("INCOME".equals(type)) {
                    income += total;
                } else if ("EXPENSE".equals(type)) {
                    expense += total;
                }

                String canonicalFund = fundKeyByLower.get(fundRaw.toLowerCase(Locale.ROOT));
                if (canonicalFund != null) {
                    if ("INCOME".equals(type)) {
                        fundBalances.merge(canonicalFund, total, Double::sum);
                    } else if ("EXPENSE".equals(type)) {
                        fundBalances.merge(canonicalFund, -total, Double::sum);
                    }
                }
            }
        }
        double currentTreasury = income - expense;

        // Fetch 6-month income & expense sums (also covers current & previous calendar months) in 1 grouped SQL query
        LocalDate sixMonthStart = today.minusMonths(5).withDayOfMonth(1);
        LocalDate currentMonthEnd = today.withDayOfMonth(today.lengthOfMonth());
        List<Object[]> monthlySums = accountRepository.sumMonthlyAmountGroupedByTypeBetween(sixMonthStart, currentMonthEnd);

        Map<YearMonth, Double> monthlyIncome = new HashMap<>();
        Map<YearMonth, Double> monthlyExpense = new HashMap<>();
        if (monthlySums != null) {
            for (Object[] row : monthlySums) {
                if (row == null || row.length < 4 || row[0] == null || row[1] == null) {
                    continue;
                }
                YearMonth ym = YearMonth.of(((Number) row[0]).intValue(), ((Number) row[1]).intValue());
                String type = row[2] != null ? row[2].toString().toUpperCase(Locale.ROOT) : "";
                double total = row[3] != null ? ((Number) row[3]).doubleValue() : 0.0;
                if ("INCOME".equals(type)) {
                    monthlyIncome.merge(ym, total, Double::sum);
                } else if ("EXPENSE".equals(type)) {
                    monthlyExpense.merge(ym, total, Double::sum);
                }
            }
        }

        YearMonth currentYm = YearMonth.from(today);
        YearMonth prevYm = currentYm.minusMonths(1);
        double currentMonthDonations = monthlyIncome.getOrDefault(currentYm, 0.0);
        double prevMonthDonations = monthlyIncome.getOrDefault(prevYm, 0.0);

        double trend = 0.0;
        if (prevMonthDonations > 0) {
            trend = ((currentMonthDonations - prevMonthDonations) / prevMonthDonations) * 100;
        } else if (currentMonthDonations > 0) {
            trend = 100.0;
        }

        // Recents activity audits (excluding logins)
        List<ActivityLog> recentActivities = activityLogRepository.findRecentActivitiesExcludingLogins(PageRequest.of(0, 10));

        // Generate dynamic last 6 months telemetry for charts
        List<String> months = new ArrayList<>();
        List<Double> incomeChart = new ArrayList<>();
        List<Double> expenseChart = new ArrayList<>();

        YearMonth startYm = currentYm.minusMonths(5);
        for (int i = 0; i < 6; i++) {
            YearMonth mYm = startYm.plusMonths(i);
            String label = mYm.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            months.add(label);
            incomeChart.add(monthlyIncome.getOrDefault(mYm, 0.0));
            expenseChart.add(monthlyExpense.getOrDefault(mYm, 0.0));
        }

        return DashboardSummary.builder()
                .totalFamilies(totalFamilies)
                .totalMembers(totalMembers)
                .upcomingBirthdaysCount(upcomingBirthdays)
                .upcomingEventsCount(upcomingEvents)
                .treasuryBalance(currentTreasury)
                .totalIncome(income)
                .totalExpense(expense)
                .monthlyDonations(currentMonthDonations)
                .monthlyDonationsTrend(trend)
                .chartMonths(months)
                .incomeChartData(incomeChart)
                .expenseChartData(expenseChart)
                .recentActivities(recentActivities)
                .fundBalances(fundBalances)
                .build();
    }
}
