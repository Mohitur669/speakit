//
//  UsageAnalytics.swift
//  SpeakIT
//
//  Model representing single source of truth usage ledger metrics
//  and daily burn-rate for the user observability dashboard.
//

import Foundation

public struct DailyUsageEntry: Codable, Identifiable, Hashable {
    public let date: String // "yyyy-MM-dd"
    public let charactersUsed: Int64
    public let requestsCount: Int

    public var id: String { date }

    public init(date: String, charactersUsed: Int64, requestsCount: Int) {
        self.date = date
        self.charactersUsed = charactersUsed
        self.requestsCount = requestsCount
    }

    public var parsedDate: Date? {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        return df.date(from: date)
    }

    public var displayLabel: String {
        guard let d = parsedDate else { return date }
        let calendar = Calendar.current
        if calendar.isDateInToday(d) { return "Today" }
        if calendar.isDateInYesterday(d) { return "Yesterday" }
        let out = DateFormatter()
        out.dateFormat = "MMM d"
        return out.string(from: d)
    }
}

public struct UsageAnalytics: Codable {
    public let plan: String
    public let monthlyLimit: Int64
    public let charactersUsed: Int64
    public let charactersRemaining: Int64
    public let usagePercentage: Double
    public let burnRatePerDay: Double
    public let projectedDaysRemaining: Double
    public let daysRemainingInMonth: Int
    public let dailyUsage: [DailyUsageEntry]?

    public init(
        plan: String,
        monthlyLimit: Int64,
        charactersUsed: Int64,
        charactersRemaining: Int64,
        usagePercentage: Double,
        burnRatePerDay: Double,
        projectedDaysRemaining: Double,
        daysRemainingInMonth: Int,
        dailyUsage: [DailyUsageEntry]? = nil
    ) {
        self.plan = plan
        self.monthlyLimit = monthlyLimit
        self.charactersUsed = charactersUsed
        self.charactersRemaining = charactersRemaining
        self.usagePercentage = usagePercentage
        self.burnRatePerDay = burnRatePerDay
        self.projectedDaysRemaining = projectedDaysRemaining
        self.daysRemainingInMonth = daysRemainingInMonth
        self.dailyUsage = dailyUsage
    }
    
    public static var sample: UsageAnalytics {
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        df.dateFormat = "yyyy-MM-dd"
        let today = Date()
        let day0 = df.string(from: today)
        let day1 = df.string(from: Calendar.current.date(byAdding: .day, value: -1, to: today) ?? today)
        let day2 = df.string(from: Calendar.current.date(byAdding: .day, value: -2, to: today) ?? today)

        return UsageAnalytics(
            plan: "PRO",
            monthlyLimit: 50_000,
            charactersUsed: 12_400,
            charactersRemaining: 37_600,
            usagePercentage: 24.8,
            burnRatePerDay: 413.3,
            projectedDaysRemaining: 91.0,
            daysRemainingInMonth: 19,
            dailyUsage: [
                DailyUsageEntry(date: day0, charactersUsed: 1_240, requestsCount: 4),
                DailyUsageEntry(date: day1, charactersUsed: 860, requestsCount: 3),
                DailyUsageEntry(date: day2, charactersUsed: 420, requestsCount: 2)
            ]
        )
    }
}
