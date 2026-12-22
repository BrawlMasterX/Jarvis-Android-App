package com.example.jarvis;

import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;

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
public final class ModelLibraryActivity_MembersInjector implements MembersInjector<ModelLibraryActivity> {
  private final Provider<ModelManager> modelManagerProvider;

  private ModelLibraryActivity_MembersInjector(Provider<ModelManager> modelManagerProvider) {
    this.modelManagerProvider = modelManagerProvider;
  }

  @Override
  public void injectMembers(ModelLibraryActivity instance) {
    injectModelManager(instance, modelManagerProvider.get());
  }

  public static MembersInjector<ModelLibraryActivity> create(
      Provider<ModelManager> modelManagerProvider) {
    return new ModelLibraryActivity_MembersInjector(modelManagerProvider);
  }

  @InjectedFieldSignature("com.example.jarvis.ModelLibraryActivity.modelManager")
  public static void injectModelManager(ModelLibraryActivity instance, ModelManager modelManager) {
    instance.modelManager = modelManager;
  }
}
