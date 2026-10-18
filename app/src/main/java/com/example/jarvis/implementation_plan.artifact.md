# Open WebUI-style Chat Management Implementation

This plan aims to transform the current single-chat interface into a multi-session chat management system, providing a professional UX similar to Open WebUI.

## Proposed Changes

### 1. Data & Persistence Layer
Implement a robust way to save and load multiple chat sessions.

#### [NEW] [ChatSession.kt](file:///home/noah/AndroidStudioProjects/Jarvis/app/src/main/java/com/example/jarvis/ChatSession.kt)
- Data class representing a single conversation.
- Fields: `id` (UUID), `title`, `messages` (List of `ChatMessage`), `lastUpdated`.

#### [NEW] [SessionManager.kt](file:///home/noah/AndroidStudioProjects/Jarvis/app/src/main/java/com/example/jarvis/SessionManager.kt)
- Handles persistence of `List<ChatSession>` using JSON serialization (via Gson or similar, or manual JSON if dependencies are limited).
- Methods: `getSessions()`, `saveSessions()`, `addSession()`, `deleteSession()`, `updateSession()`.

### 2. UI Layer (Layouts)
Update the layout to support a sidebar (Drawer) for navigation.

#### [MODIFY] [activity_main.xml](file:///home/noah/AndroidStudioProjects/Jarvis/app/src/main/res/layout/activity_main.xml)
- Wrap the existing layout in a `androidx.drawerlayout.widget.DrawerLayout`.
- Add a `com.google.android.material.navigation.NavigationView` as the drawer.
- Replace the `clearChatButton` with a `newChatButton`.

#### [NEW] [item_chat_session.xml](file:///home/noah/AndroidStudioProjects/Jarvis/app/src/main/res/layout/item_chat_session.xml)
- A simple layout for the chat history items in the sidebar (Title + Icon).

### 3. Logic Layer (MainActivity)
Orchestrate the session switching and automated titling.

#### [MODIFY] [MainActivity.kt](file:///home/noah/AndroidStudioProjects/Jarvis/app/src/main/java/com/example/jarvis/MainActivity.kt)
- **State Management:** Track `activeSession: ChatSession?`.
- **Drawer Integration:** Handle opening/closing the drawer and selecting sessions.
- **New Chat Logic:** When "New Chat" is clicked, create a blank session and clear the UI.
- **Automated Titling:** After the first AI response is received, generate a title based on the user's prompt and save the session.
- **Session Switching:** Update `chatHistory` and `chatAdapter` when a user selects an old chat.
- **Sidebar Sync:** Refresh the sidebar list whenever a session is added, updated, or deleted.

## Verification Plan

### Manual Verification
1.  **New Chat:** Click "New Chat" -> UI clears -> Start typing -> AI responds -> A new entry appears in the sidebar.
2.  **Persistence:** Start a chat -> Close app -> Reopen app -> Check if the chat is still in the sidebar.
3.  **Switching:** Select an old chat from sidebar -> Verify messages appear correctly in the main view.
4.  **Titling:** Verify that the chat title is automatically generated after the first turn.
5.  **Deletion:** (If implemented) Verify that deleting a chat removes it from the list and UI.
