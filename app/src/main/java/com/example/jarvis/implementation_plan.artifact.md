# Professional Refactor & UX Polish

This plan aims to improve the app's architectural quality and perfect the "premium" user experience.

## Goals
1. **Perfect Keyboard Handling**: Ensure the chat list responds fluidly to the keyboard appearing/disappearing.
2. **Architectural Refactor**:
    * Move from a monolithic `MainActivity.kt` to a clean, layered architecture.
    * Implement a Domain Layer with Use Cases.
    * Implement a clean UI layer (Screens, Components, Theme).
    * Follow Unidirectional Data Flow (UDF).

## Proposed Changes

### 1. [UI Layer] Modularization
Moving all UI-related code out of `MainActivity`.

#### [NEW] `com.example.jarvis.ui.theme.Theme.kt`
- Contains `JarvisTheme`.

#### [NEW] `com.example.jarvis.ui.components.ChatComponents.kt`
- Contains `MessageBubble`, `ChatEmptyState`, and `ThinkingAnimation`.

#### [NEW] `com.example.jarvis.ui.screens.MainScreen.kt`
- Contains `MainScreen` logic and the refined keyboard-handling layout.

#### [MODIFY] `com.example.jarvis.MainActivity.kt`
- Reduced to just `onCreate` and `setContent`.

### 2. [Domain Layer] Separation of Concerns
Decoupling the ViewModel from the low-level implementation.

#### [NEW] `com.example.jarvis.domain.usecase.SendMessageUseCase.kt`
- Encapsulates the logic for sending a message (interaction with `ModelManager` and `SessionManager`).

#### [MODIFY] `com.example.jarvis.ChatViewModel.kt`
- Uses `SendMessageUseCase` instead of calling `ModelManager` directly.

## Verification Plan

### Manual Verification
- **Keyboard Test**: Open keyboard in chat, ensure the list scrolls smoothly and the input bar stays above the keyboard.
- **Empty State Test**: Start a new chat and ensure the "JARVIS" empty state is visible.
- **Flow Test**: Send a message, ensure the "Thinking" animation appears and the response streams in correctly.
- **Navigation Test**: Ensure the drawer and model selection still work.
