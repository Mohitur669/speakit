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
