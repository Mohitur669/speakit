//
//  SpeakITApp.swift
//  SpeakIT
//
//  Application entry point.
//

import SwiftUI

@main
struct SpeakITApp: App {
    @State private var appState = AppState.shared
    
    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(appState)
        }
    }
}
