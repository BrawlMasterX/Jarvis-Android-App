package com.example.jarvis.di;

import android.content.Context;
import com.example.jarvis.ModelManager;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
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
public final class AppModule_ProvideModelManagerFactory implements Factory<ModelManager> {
  private final Provider<Context> contextProvider;

  private AppModule_ProvideModelManagerFactory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public ModelManager get() {
    return provideModelManager(contextProvider.get());
  }

  public static AppModule_ProvideModelManagerFactory create(Provider<Context> contextProvider) {
    return new AppModule_ProvideModelManagerFactory(contextProvider);
  }

  public static ModelManager provideModelManager(Context context) {
    return Preconditions.checkNotNullFromProvides(AppModule.INSTANCE.provideModelManager(context));
  }
}
