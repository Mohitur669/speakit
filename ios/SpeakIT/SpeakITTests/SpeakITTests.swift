//
//  SpeakITTests.swift
//  SpeakITTests
//

import XCTest
@testable import SpeakIT

@MainActor
final class SpeakITTests: XCTestCase {

    func testAllCoreDomainAndEndpointLogicPass() async {
        let passed = await SpeakITLogicTests.runAllTests()
        XCTAssertTrue(passed, "All SpeakIT core logic assertions must pass")
    }

    func testStoreKitProcessVerifiedTransactionSyncsBeforeFinishing() async {
        var events: [String] = []
        let ok = await StoreKitService.processVerifiedTransaction(
            syncBackend: { events.append("sync") },
            finishTransaction: { events.append("finish") }
        )
        XCTAssertTrue(ok)
        XCTAssertEqual(events, ["sync", "finish"])
    }

    func testStoreKitProcessVerifiedTransactionDoesNotFinishWhenSyncThrows() async {
        var finishCalled = false
        let ok = await StoreKitService.processVerifiedTransaction(
            syncBackend: { throw APIError.serverError(statusCode: 503, message: "Backend unavailable") },
            finishTransaction: { finishCalled = true }
        )
        XCTAssertFalse(ok)
        XCTAssertFalse(finishCalled, "Transaction must stay unfinished on sync error so StoreKit retries")
    }

    func testHttpClientPostsSessionInvalidatedOn401MultiLoginOutsideLoginRoute() async throws {
        MockURLProtocol.handler = { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 401,
                httpVersion: nil,
                headerFields: ["X-Logout-Reason": "MULTI_LOGIN"]
            )!
            return (response, Data())
        }

        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockURLProtocol.self]
        let client = HTTPClient(configuration: config)

        let exp = expectation(forNotification: .speakitSessionInvalidated, object: nil) { note in
            (note.userInfo?["isMultiLogin"] as? Bool) == true
        }

        do {
            let _: EmptyResponse = try await client.request(.userProfile, method: "GET")
            XCTFail("Expected APIError.unauthorized")
        } catch APIError.unauthorized {
            // Expected
        }

        await fulfillment(of: [exp], timeout: 2.0)
    }

    func testHttpClientDoesNotBroadcastSessionInvalidatedOn401LoginAttempt() async throws {
        MockURLProtocol.handler = { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 401,
                httpVersion: nil,
                headerFields: nil
            )!
            return (response, Data())
        }

        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockURLProtocol.self]
        let client = HTTPClient(configuration: config)

        var receivedNotification = false
        let token = NotificationCenter.default.addObserver(
            forName: .speakitSessionInvalidated,
            object: nil,
            queue: .main
        ) { _ in
            receivedNotification = true
        }
        defer { NotificationCenter.default.removeObserver(token) }

        do {
            let _: EmptyResponse = try await client.request(.login, method: "POST")
            XCTFail("Expected APIError.unauthorized")
        } catch APIError.unauthorized {
            // Expected
        }

        try await Task.sleep(for: .milliseconds(50))
        XCTAssertFalse(receivedNotification, "Invalid credentials on /api/auth/login must not trigger session eviction")
    }

    func testDeviceBaseURLFallbackResolvesToProductionInReleaseAndAssertsInDebug() {
        let releaseResolved = APIEndpoint.resolveDeviceBaseURL(
            plistURL: "$(IOS_API_BASE_URL)",
            envURL: nil,
            plistBackupURL: "",
            isDebugBuild: false
        )
        XCTAssertEqual(releaseResolved, "https://speakit-prod-api.mohitur.com")
        XCTAssertFalse(releaseResolved.contains("localhost"))

        let releaseLocalhostBlocked = APIEndpoint.resolveDeviceBaseURL(
            plistURL: "http://localhost:8080",
            envURL: nil,
            plistBackupURL: nil,
            isDebugBuild: false
        )
        XCTAssertEqual(releaseLocalhostBlocked, "https://speakit-prod-api.mohitur.com")

        var debugAsserted = false
        _ = APIEndpoint.resolveDeviceBaseURL(
            plistURL: "$(IOS_API_BASE_URL)",
            envURL: "",
            plistBackupURL: nil,
            isDebugBuild: true,
            onMissingDebugConfig: { _ in debugAsserted = true }
        )
        XCTAssertTrue(debugAsserted, "Debug device build must assert instead of silently falling back")

        let validCustom = APIEndpoint.resolveDeviceBaseURL(
            plistURL: "api.custom.example.com/",
            envURL: nil,
            plistBackupURL: nil,
            isDebugBuild: false
        )
        XCTAssertEqual(validCustom, "https://api.custom.example.com")
    }

    func testSarvamPcmFrameCapacityGuardsZeroAndInvalidSampleRatesWithoutForceUnwrap() {
        XCTAssertNil(SarvamLiveSTTService.computePcmFrameCapacity(frameLength: 2048, inputSampleRate: 0))
        XCTAssertNil(SarvamLiveSTTService.computePcmFrameCapacity(frameLength: 2048, inputSampleRate: -48000))
        XCTAssertNil(SarvamLiveSTTService.computePcmFrameCapacity(frameLength: 0, inputSampleRate: 48000))
        XCTAssertEqual(SarvamLiveSTTService.computePcmFrameCapacity(frameLength: 2048, inputSampleRate: 48000), 683)
    }

    func testWebSocketURLBuildersUseShortLivedTicketAndNeverEmbedToken() {
        let sttURL = SarvamLiveSTTService.buildWebSocketURL(
            baseURL: "https://api.speakit.example.com",
            ticket: "ws_tkt_abc123",
            languageCode: "hi-IN",
            mode: "translate"
        )
        XCTAssertNotNil(sttURL)
        XCTAssertEqual(sttURL?.scheme, "wss")
        XCTAssertTrue(sttURL?.query?.contains("ticket=ws_tkt_abc123") == true)
        XCTAssertFalse(sttURL?.absoluteString.contains("token=") == true)

        let ttsURL = ElevenLabsLiveStreamTTSService.buildWebSocketURL(
            baseURL: "https://api.speakit.example.com",
            ticket: "ws_tkt_xyz789",
            voiceId: "voice 1"
        )
        XCTAssertNotNil(ttsURL)
        XCTAssertEqual(ttsURL?.scheme, "wss")
        XCTAssertTrue(ttsURL?.query?.contains("ticket=ws_tkt_xyz789") == true)
        XCTAssertFalse(ttsURL?.absoluteString.contains("token=") == true)
    }

    func testDeleteAccountRequestBodyIncludesPasswordAndRejectsBlank() throws {
        XCTAssertNil(ProfileSettingsView.encodeDeleteAccountBody(password: "   "))
        let body = ProfileSettingsView.encodeDeleteAccountBody(password: "MySecret#123")
        XCTAssertNotNil(body)
        let decoded = try JSONSerialization.jsonObject(with: body!) as? [String: Any]
        XCTAssertEqual(decoded?["password"] as? String, "MySecret#123")
    }

    func testDeleteAccount401WrongPasswordDoesNotEvictSession() async throws {
        MockURLProtocol.handler = { request in
            XCTAssertEqual(request.httpMethod, "DELETE")
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 401,
                httpVersion: nil,
                headerFields: nil
            )!
            let payload = #"{"status":401,"error":"Unauthorized","message":"Invalid password confirmation"}"#
            return (response, Data(payload.utf8))
        }

        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockURLProtocol.self]
        let client = HTTPClient(configuration: config)

        var receivedNotification = false
        let token = NotificationCenter.default.addObserver(
            forName: .speakitSessionInvalidated,
            object: nil,
            queue: .main
        ) { _ in
            receivedNotification = true
        }
        defer { NotificationCenter.default.removeObserver(token) }

        do {
            let _: EmptyResponse = try await client.request(
                .deleteAccount,
                method: "DELETE",
                body: Data(#"{"password":"wrong"}"#.utf8)
            )
            XCTFail("Expected APIError.serverError for wrong password confirmation")
        } catch let APIError.serverError(statusCode, message) {
            XCTAssertEqual(statusCode, 401)
            XCTAssertEqual(message, "Invalid password confirmation")
        }

        try await Task.sleep(for: .milliseconds(50))
        XCTAssertFalse(receivedNotification, "Wrong password confirmation on account deletion must not broadcast session eviction")
    }

    func testDeleteAccount401SessionEvictedStillBroadcastsInvalidated() async throws {
        MockURLProtocol.handler = { request in
            let response = HTTPURLResponse(
                url: request.url!,
                statusCode: 401,
                httpVersion: nil,
                headerFields: ["X-Logout-Reason": "MULTI_LOGIN"]
            )!
            return (response, Data())
        }

        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockURLProtocol.self]
        let client = HTTPClient(configuration: config)

        let exp = expectation(forNotification: .speakitSessionInvalidated, object: nil) { note in
            (note.userInfo?["isMultiLogin"] as? Bool) == true
        }

        do {
            let _: EmptyResponse = try await client.request(
                .deleteAccount,
                method: "DELETE",
                body: Data(#"{"password":"secret"}"#.utf8)
            )
            XCTFail("Expected APIError.unauthorized")
        } catch APIError.unauthorized {
            // Expected
        }

        await fulfillment(of: [exp], timeout: 2.0)
    }
}

private final class MockURLProtocol: URLProtocol, @unchecked Sendable {
    nonisolated(unsafe) static var handler: ((URLRequest) throws -> (HTTPURLResponse, Data))?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let handler = Self.handler else {
            client?.urlProtocol(self, didFailWithError: URLError(.unknown))
            return
        }
        do {
            let (response, data) = try handler(request)
            client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: data)
            client?.urlProtocolDidFinishLoading(self)
        } catch {
            client?.urlProtocol(self, didFailWithError: error)
        }
    }

    override func stopLoading() {}
}
