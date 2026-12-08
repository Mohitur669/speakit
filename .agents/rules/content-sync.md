# Rule: Legal & company content synchronization (frontend & iOS)

Whenever any legal, policy, or company content is created, modified, or
updated in the frontend —

- `frontend/src/app/features/marketing/legal/terms`
- `frontend/src/app/features/marketing/legal/privacy`
- `frontend/src/app/features/marketing/legal/about`
- `frontend/src/app/features/marketing/legal/contact`
- `frontend/src/app/features/marketing/legal/blog`

— the corresponding native in-app sheets in the iOS app must always be
synchronized to maintain exact content parity in the same change:

- `TermsOfServiceSheet.swift`
- `PrivacyPolicySheet.swift`
- `AboutSpeakITSheet.swift`
- `ContactSupportSheet.swift`
- `BlogUpdatesSheet.swift`

Never redirect iOS users to external web links for legal or company
information — always present native in-app views. A frontend-only change to
any of the five content areas above is incomplete until its iOS counterpart
is updated to match.
