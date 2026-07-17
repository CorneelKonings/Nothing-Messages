# Implementation Plan - Google Contact Import & SMS Sync

This plan outlines the steps to add Google Contact import functionality using Google Identity Services (Authorization) and improving the automatic sync of past SMS messages.

## User Review Required

> [!IMPORTANT]
> To enable Google Contact sync, we will implement an authorization flow using `AuthorizationClient` from Google Identity Services. This will prompt the user to grant permission to read their Google Contacts (`https://www.googleapis.com/auth/contacts.readonly`).

> [!NOTE]
> We will trigger the contact sync immediately after a successful login/authorization. This ensures that the user's contacts are available as soon as they start using the app.

## Proposed Changes

### Dependencies

#### [MODIFY] [libs.versions.toml](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/gradle/libs.versions.toml)
- Add `play-services-auth` dependency for `AuthorizationClient`.
- Add Google People API client libraries.

#### [MODIFY] [build.gradle.kts (app)](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/app/build.gradle.kts)
- Include the new dependencies.

---

### Authentication & Authorization

#### [MODIFY] [LoginScreen.kt](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/app/src/main/java/com/example/ui/screens/LoginScreen.kt)
- Integrate `Identity.getAuthorizationClient(activity).authorize(...)` into the login flow.
- Capture the `accessToken` from the `AuthorizationResult`.

#### [MODIFY] [MainViewModel.kt](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/app/src/main/java/com/example/ui/screens/MainViewModel.kt)
- Add a method `syncGoogleContacts(accessToken: String)` to initiate the sync.
- Store the sync status to avoid redundant syncs.

---

### Contact Sync Logic

#### [NEW] [GoogleContactsSyncManager.kt](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/app/src/main/java/com/example/data/service/GoogleContactsSyncManager.kt)
- Use the Google People API to fetch the user's contacts.
- Import these contacts into the app's database (`ChatEntity`) or local device contacts if appropriate.

---

### SMS Sync Improvements

#### [MODIFY] [MainViewModel.kt](file:///C:/Users/rat17/StudioProjects/Nothing-Messages/nothing-messages/app/src/main/java/com/example/ui/screens/MainViewModel.kt)
- Refine `importSystemMessages()` to be more robust (e.g., handling batch inserts, improved duplicate detection).
- Ensure it's triggered automatically when permissions are granted in `SmsOnboarding`.

## Verification Plan

### Automated Tests
- Unit test for `GoogleContactsSyncManager` mapping logic.
- Verify `importSystemMessages` logic with simulated SMS data.

### Manual Verification
- Perform a fresh login and verify the "Contacts" permission request from Google.
- Confirm Google contacts appear in the conversation list.
- Verify that all existing device SMS messages are imported correctly during onboarding.
