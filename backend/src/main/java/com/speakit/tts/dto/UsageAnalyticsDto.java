package com.speakit.tts.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageAnalyticsDto {

    private String plan;
    private long monthlyLimit;
    private long charactersUsed;
    private long charactersRemaining;
    private double usagePercentage;
    private double burnRatePerDay;
    private double projectedDaysRemaining;
    private int daysRemainingInMonth;
    private List<DailyUsageDto> dailyUsage;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyUsageDto {
        private String date;
        private long charactersUsed;
        private int requestsCount;
    }
}
