package com.example.jarvis;

import com.example.jarvis.domain.usecase.SendMessageUseCase;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class ChatViewModel_Factory implements Factory<ChatViewModel> {
  private final Provider<ModelManager> modelManagerProvider;

  private final Provider<SendMessageUseCase> sendMessageUseCaseProvider;

  private final Provider<SessionManager> sessionManagerProvider;

  private ChatViewModel_Factory(Provider<ModelManager> modelManagerProvider,
      Provider<SendMessageUseCase> sendMessageUseCaseProvider,
      Provider<SessionManager> sessionManagerProvider) {
    this.modelManagerProvider = modelManagerProvider;
    this.sendMessageUseCaseProvider = sendMessageUseCaseProvider;
    this.sessionManagerProvider = sessionManagerProvider;
  }

  @Override
  public ChatViewModel get() {
    return newInstance(modelManagerProvider.get(), sendMessageUseCaseProvider.get(), sessionManagerProvider.get());
  }

  public static ChatViewModel_Factory create(Provider<ModelManager> modelManagerProvider,
      Provider<SendMessageUseCase> sendMessageUseCaseProvider,
      Provider<SessionManager> sessionManagerProvider) {
    return new ChatViewModel_Factory(modelManagerProvider, sendMessageUseCaseProvider, sessionManagerProvider);
  }

  public static ChatViewModel newInstance(ModelManager modelManager,
      SendMessageUseCase sendMessageUseCase, SessionManager sessionManager) {
    return new ChatViewModel(modelManager, sendMessageUseCase, sessionManager);
  }
}
