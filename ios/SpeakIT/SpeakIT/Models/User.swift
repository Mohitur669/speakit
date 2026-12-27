//
//  User.swift
//  SpeakIT
//
//  User domain model matching Spring Boot UserResponse / AuthResponse DTO.
//

import Foundation

struct User: Codable, Identifiable {
    let id: Int64
    let username: String
    let email: String
    let fullName: String
    let role: String?
    let planType: PlanType
    let status: String?
    let subscriptionStatus: String?
    let planExpiry: Date?
    let characterLimit: Int
    var charactersUsed: Int
    let phoneNumber: String?
    let avatarStorageKey: String?
    let dailyCount: Int
    let dailyLimit: Int
    let emailVerified: Bool
    
    init(
        id: Int64 = 1,
        username: String,
        email: String,
        fullName: String? = nil,
        role: String? = "ROLE_USER",
        planType: PlanType = .free,
        status: String? = "ACTIVE",
        subscriptionStatus: String? = "ACTIVE",
        planExpiry: Date? = nil,
        characterLimit: Int? = nil,
        charactersUsed: Int = 0,
        phoneNumber: String? = nil,
        avatarStorageKey: String? = nil,
        dailyCount: Int = 0,
        dailyLimit: Int = 20,
        emailVerified: Bool = true
    ) {
        self.id = id
        self.username = username
        self.email = email
        self.fullName = fullName ?? username.capitalized
        self.role = role
        self.planType = planType
        self.status = status
        self.subscriptionStatus = subscriptionStatus
        self.planExpiry = planExpiry
        self.characterLimit = characterLimit ?? planType.monthlyQuota
        self.charactersUsed = charactersUsed
        self.phoneNumber = phoneNumber
        self.avatarStorageKey = avatarStorageKey
        self.dailyCount = dailyCount
        self.dailyLimit = dailyLimit
        self.emailVerified = emailVerified
    }
    
    enum CodingKeys: String, CodingKey {
        case id, username, email, fullName, role, planType, status, subscriptionStatus, planExpiry, characterLimit, charactersUsed
        case phoneNumber, avatarStorageKey, dailyCount, dailyLimit, emailVerified
    }
    
    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = (try? container.decode(Int64.self, forKey: .id)) ?? 1
        let uname = (try? container.decode(String.self, forKey: .username)) ?? "user"
        self.username = uname
        self.email = (try? container.decode(String.self, forKey: .email)) ?? ""
        self.fullName = (try? container.decode(String.self, forKey: .fullName)) ?? uname.capitalized
        self.role = try? container.decode(String.self, forKey: .role)
        
        if let rawPlan = try? container.decode(PlanType.self, forKey: .planType) {
            self.planType = rawPlan
        } else if let planStr = try? container.decode(String.self, forKey: .planType),
                  let resolvedPlan = PlanType(rawValue: planStr.uppercased()) {
            self.planType = resolvedPlan
        } else {
            self.planType = .free
        }
        
        self.status = (try? container.decode(String.self, forKey: .status)) ?? "ACTIVE"
        self.subscriptionStatus = try? container.decode(String.self, forKey: .subscriptionStatus)
        
        if let dateStr = try? container.decode(String.self, forKey: .planExpiry) {
            self.planExpiry = User.parseDate(dateStr)
        } else if let dateParts = try? container.decode([Int].self, forKey: .planExpiry), dateParts.count >= 3 {
            var comps = DateComponents()
            comps.year = dateParts[0]
            comps.month = dateParts[1]
            comps.day = dateParts[2]
            comps.hour = dateParts.count > 3 ? dateParts[3] : 0
            comps.minute = dateParts.count > 4 ? dateParts[4] : 0
            comps.second = dateParts.count > 5 ? dateParts[5] : 0
            comps.nanosecond = dateParts.count > 6 ? dateParts[6] : 0
            self.planExpiry = Calendar(identifier: .gregorian).date(from: comps)
        } else if let timestamp = try? container.decode(Double.self, forKey: .planExpiry) {
            self.planExpiry = Date(timeIntervalSince1970: timestamp > 10000000000 ? timestamp / 1000 : timestamp)
        } else {
            self.planExpiry = nil
        }
        
        let limit = try? container.decode(Int.self, forKey: .characterLimit)
        self.characterLimit = limit ?? self.planType.monthlyQuota
        self.charactersUsed = (try? container.decode(Int.self, forKey: .charactersUsed)) ?? 0
        self.phoneNumber = try? container.decode(String.self, forKey: .phoneNumber)
        self.avatarStorageKey = try? container.decode(String.self, forKey: .avatarStorageKey)
        self.dailyCount = (try? container.decode(Int.self, forKey: .dailyCount)) ?? 0
        self.dailyLimit = (try? container.decode(Int.self, forKey: .dailyLimit)) ?? 20
        self.emailVerified = (try? container.decode(Bool.self, forKey: .emailVerified)) ?? true
    }
    
    static func parseDate(_ dateString: String) -> Date? {
        let trimmed = dateString.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }

        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        if let d = formatter.date(from: trimmed) { return d }
        formatter.formatOptions = [.withInternetDateTime]
        if let d = formatter.date(from: trimmed) { return d }

        // Normalize Jackson LocalDateTime strings (e.g., 1..9 fractional digits -> 3 digits)
        let normalized = Self.normalizeFractionalSeconds(in: trimmed)
        let df = DateFormatter()
        df.locale = Locale(identifier: "en_US_POSIX")
        for format in [
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        ] {
            df.dateFormat = format
            if let d = df.date(from: normalized) { return d }
        }
        return nil
    }

    private static func normalizeFractionalSeconds(in value: String) -> String {
        guard let dotIndex = value.firstIndex(of: ".") else { return value }
        let prefix = value[..<dotIndex]
        let afterDot = value[value.index(after: dotIndex)...]
        let digits = afterDot.prefix(while: \.isNumber)
        let suffix = afterDot.dropFirst(digits.count)
        guard !digits.isEmpty else { return String(prefix) + String(suffix) }
        let paddedMillis = String(digits.prefix(3)).padding(toLength: 3, withPad: "0", startingAt: 0)
        return "\(prefix).\(paddedMillis)\(suffix)"
    }
    
    var formattedExpiry: String? {
        guard let planExpiry = planExpiry else { return nil }
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .none
        return formatter.string(from: planExpiry)
    }
    
    var daysRemaining: Int? {
        guard let planExpiry = planExpiry else { return nil }
        if planExpiry <= Date() { return 0 }
        let calendar = Calendar.current
        let startToday = calendar.startOfDay(for: Date())
        let startExpiry = calendar.startOfDay(for: planExpiry)
        let diff = calendar.dateComponents([.day], from: startToday, to: startExpiry).day ?? 0
        return max(0, diff)
    }

    var expiresToday: Bool {
        guard planType != .free, isSubscriptionActive, let expiry = planExpiry, expiry > Date() else {
            return false
        }
        return (daysRemaining ?? 1) == 0
    }
    
    var isSubscriptionActive: Bool {
        if planType == .free { return true }
        if let expiry = planExpiry, expiry <= Date() {
            return false
        }
        let status = (subscriptionStatus ?? "ACTIVE")
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .uppercased()
        return status == "ACTIVE" || status == "TRIAL"
    }

    var isPlanExpired: Bool {
        planType != .free && !isSubscriptionActive
    }

    var effectivePlanType: PlanType {
        isSubscriptionActive ? planType : .free
    }

    func effectiveCharacterLimit(freeLimit: Int = PlanType.free.monthlyQuota) -> Int {
        isPlanExpired ? freeLimit : characterLimit
    }
    
    var remainingCharacters: Int {
        max(0, characterLimit - charactersUsed)
    }
    
    var usagePercentage: Double {
        guard characterLimit > 0 else { return 0 }
        return min(1.0, Double(charactersUsed) / Double(characterLimit))
    }
    
    var initials: String {
        let trimmed = fullName.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            return "U"
        }
        let parts = trimmed.split(separator: " ")
        if parts.count >= 2 {
            let first = parts[0].prefix(1)
            let second = parts[1].prefix(1)
            return "\(first)\(second)".uppercased()
        }
        return String(trimmed.prefix(1)).uppercased()
    }
    
    func updatingAvatarUrl(_ newUrl: String?) -> User {
        User(
            id: self.id,
            username: self.username,
            email: self.email,
            fullName: self.fullName,
            role: self.role,
            planType: self.planType,
            status: self.status,
            subscriptionStatus: self.subscriptionStatus,
            planExpiry: self.planExpiry,
            characterLimit: self.characterLimit,
            charactersUsed: self.charactersUsed,
            phoneNumber: self.phoneNumber,
            avatarStorageKey: newUrl,
            dailyCount: self.dailyCount,
            dailyLimit: self.dailyLimit,
            emailVerified: self.emailVerified
        )
    }

    func updatingCharactersUsed(_ newUsed: Int) -> User {
        User(
            id: self.id,
            username: self.username,
            email: self.email,
            fullName: self.fullName,
            role: self.role,
            planType: self.planType,
            status: self.status,
            subscriptionStatus: self.subscriptionStatus,
            planExpiry: self.planExpiry,
            characterLimit: self.characterLimit,
            charactersUsed: newUsed,
            phoneNumber: self.phoneNumber,
            avatarStorageKey: self.avatarStorageKey,
            dailyCount: self.dailyCount,
            dailyLimit: self.dailyLimit,
            emailVerified: self.emailVerified
        )
    }
    
    // Sample mockup user for previews & offline
    static var sample: User {
        User(
            id: -1,
            username: "mohit",
            email: "mohit@example.com",
            fullName: "Mohit Sharma",
            role: "ROLE_USER",
            planType: .pro,
            status: "ACTIVE",
            characterLimit: 5000,
            charactersUsed: 0
        )
    }
}
