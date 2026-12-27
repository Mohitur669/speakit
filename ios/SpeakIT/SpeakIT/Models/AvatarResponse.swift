//
//  AvatarResponse.swift
//  SpeakIT
//
//  Minimal response model for avatar upload and deletion endpoints.
//

import Foundation

public struct AvatarResponse: Codable {
    public let avatarStorageKey: String?
    public let action: String?
    public let dailyLimit: Int
    public let remainingChangesToday: Int
    public let updatedAt: String?
    
    public init(
        avatarStorageKey: String? = nil,
        action: String? = nil,
        dailyLimit: Int = 2,
        remainingChangesToday: Int = 2,
        updatedAt: String? = nil
    ) {
        self.avatarStorageKey = avatarStorageKey
        self.action = action
        self.dailyLimit = dailyLimit
        self.remainingChangesToday = remainingChangesToday
        self.updatedAt = updatedAt
    }
}
