package com.example.jarvis.domain.usecase;

import android.content.Context;
import com.example.jarvis.ModelManager;
import com.example.jarvis.SessionManager;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class SendMessageUseCase_Factory implements Factory<SendMessageUseCase> {
  private final Provider<ModelManager> modelManagerProvider;

  private final Provider<SessionManager> sessionManagerProvider;

  private final Provider<Context> contextProvider;

  private SendMessageUseCase_Factory(Provider<ModelManager> modelManagerProvider,
      Provider<SessionManager> sessionManagerProvider, Provider<Context> contextProvider) {
    this.modelManagerProvider = modelManagerProvider;
    this.sessionManagerProvider = sessionManagerProvider;
    this.contextProvider = contextProvider;
  }

  @Override
  public SendMessageUseCase get() {
    return newInstance(modelManagerProvider.get(), sessionManagerProvider.get(), contextProvider.get());
  }

  public static SendMessageUseCase_Factory create(Provider<ModelManager> modelManagerProvider,
      Provider<SessionManager> sessionManagerProvider, Provider<Context> contextProvider) {
    return new SendMessageUseCase_Factory(modelManagerProvider, sessionManagerProvider, contextProvider);
  }

  public static SendMessageUseCase newInstance(ModelManager modelManager,
      SessionManager sessionManager, Context context) {
    return new SendMessageUseCase(modelManager, sessionManager, context);
  }
}
