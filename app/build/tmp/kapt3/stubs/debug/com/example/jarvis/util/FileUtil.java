package com.example.jarvis.util;

@kotlin.Metadata(mv = {2, 2, 0}, k = 1, xi = 48, d1 = {"\u00004\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0010\u0007\n\u0002\u0010\u0002\n\u0000\b\u00c6\u0002\u0018\u00002\u00020\u0001B\t\b\u0002\u00a2\u0006\u0004\b\u0002\u0010\u0003J8\u0010\u0006\u001a\u0004\u0018\u00010\u00072\u0006\u0010\b\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\u000b2\u0006\u0010\f\u001a\u00020\u00052\u0016\b\u0002\u0010\r\u001a\u0010\u0012\u0004\u0012\u00020\u000f\u0012\u0004\u0012\u00020\u0010\u0018\u00010\u000eR\u000e\u0010\u0004\u001a\u00020\u0005X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0011"}, d2 = {"Lcom/example/jarvis/util/FileUtil;", "", "<init>", "()V", "TAG", "", "copyUriToInternalStorage", "Ljava/io/File;", "context", "Landroid/content/Context;", "uri", "Landroid/net/Uri;", "fileName", "onProgress", "Lkotlin/Function1;", "", "", "app_debug"})
public final class FileUtil {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String TAG = "FileUtil";
    @org.jetbrains.annotations.NotNull()
    public static final com.example.jarvis.util.FileUtil INSTANCE = null;
    
    private FileUtil() {
        super();
    }
    
    /**
     * Copies a file from a [Uri] to the app's internal [Context.filesDir] with optional progress callback.
     *
     * @param context The application context.
     * @param uri The URI of the source file.
     * @param fileName The desired name of the file in internal storage.
     * @param onProgress Callback receiving progress float from 0.0 to 1.0.
     * @return The [File] object pointing to the copied file, or null if the operation failed.
     */
    @org.jetbrains.annotations.Nullable()
    public final java.io.File copyUriToInternalStorage(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    android.net.Uri uri, @org.jetbrains.annotations.NotNull()
    java.lang.String fileName, @org.jetbrains.annotations.Nullable()
    kotlin.jvm.functions.Function1<? super java.lang.Float, kotlin.Unit> onProgress) {
        return null;
    }
}