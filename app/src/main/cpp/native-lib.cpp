#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <thread>
#include <chrono>
#include <algorithm>
#include <cstring>
#include <cstdio>
#include <android/log.h>
#include <sys/stat.h>
#include "llama.h"

#define LOG_TAG "JarvisNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::mutex g_model_mutex;
static std::string g_current_model_path;
static llama_model* g_model = nullptr;

static bool file_exists(const std::string& path) {
    struct stat buffer{};
    return (stat(path.c_str(), &buffer) == 0);
}

static bool load_model_locked(const std::string& path) {
    if (g_model != nullptr && g_current_model_path == path) {
        return true; // Bereits geladen: echtes Noop
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    LOGI("Lade GGUF Modell wirklich in den RAM: %s", path.c_str());
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0; // CPU inference on Android
    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (g_model != nullptr) {
        g_current_model_path = path;
        LOGI("Modell geladen. Exakte Tensor-Groesse: %lld Bytes", (long long)llama_model_size(g_model));
        return true;
    }
    g_current_model_path.clear();
    return false;
}

// Gibt das Modell WIRKLICH aus dem RAM frei (llama_model_free).
static void unload_model_locked() {
    if (g_model != nullptr) {
        LOGI("Entlade Modell wirklich aus dem RAM: %s", g_current_model_path.c_str());
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_current_model_path.clear();
}

// Liest einen numerischen Wert aus /proc/self/status (z. B. "VmRSS:  123456 kB").
// Echte Kernel-Werte, keine Schaetzungen.
static long read_proc_status_kb(const char* field) {
    FILE* f = fopen("/proc/self/status", "r");
    if (f == nullptr) return -1;
    char line[256];
    long value = -1;
    const size_t field_len = strlen(field);
    while (fgets(line, sizeof(line), f) != nullptr) {
        if (strncmp(line, field, field_len) == 0) {
            const char* colon = strchr(line, ':');
            if (colon != nullptr) {
                value = strtol(colon + 1, nullptr, 10);
            }
            break;
        }
    }
    fclose(f);
    return value;
}

static std::string format_chat_prompt(llama_model* model, const std::string& user_prompt) {
    const char* tmpl = llama_model_chat_template(model, nullptr);

    llama_chat_message messages[2];
    messages[0].role = "system";
    messages[0].content = "Du bist Jarvis, ein hilfsbereiter und intelligenter KI-Assistent. Antworte immer präzise, freundlich und auf Deutsch.";
    messages[1].role = "user";
    messages[1].content = user_prompt.c_str();

    if (tmpl != nullptr) {
        int32_t needed = llama_chat_apply_template(tmpl, messages, 2, true, nullptr, 0);
        if (needed > 0) {
            std::vector<char> buf(needed + 1);
            int32_t res = llama_chat_apply_template(tmpl, messages, 2, true, buf.data(), static_cast<int32_t>(buf.size()));
            if (res > 0) {
                return std::string(buf.data(), res);
            }
        }
    }

    // ChatML / Instruct Fallback for models without embedded template
    return "<|im_start|>system\nDu bist Jarvis, ein hilfsbereiter und intelligenter KI-Assistent. Antworte immer präzise, freundlich und auf Deutsch.<|im_end|>\n"
           "<|im_start|>user\n" + user_prompt + "<|im_end|>\n"
           "<|im_start|>assistant\n";
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
    llama_backend_init();
    LOGI("llama_backend_init successfully called");
    return JNI_VERSION_1_6;
}

static void add_thinking_logit_bias_if_disabled(
        llama_sampler* smpl,
        const llama_vocab* vocab,
        bool disableThinking) {

    if (!disableThinking || vocab == nullptr || smpl == nullptr) return;

    const char* think_tags[] = {
        "<think>", " <think>", "\n<think>",
        "<thought>", " <thought>", "\n<thought>",
        "<reasoning>", " <reasoning>", "\n<reasoning>"
    };

    std::vector<llama_token> banned_tokens;
    for (const char* tag : think_tags) {
        auto tag_len = static_cast<int32_t>(strlen(tag));
        int n_tokens = -llama_tokenize(vocab, tag, tag_len, nullptr, 0, false, false);
        if (n_tokens > 0) {
            std::vector<llama_token> tok_buf(n_tokens);
            int count = llama_tokenize(vocab, tag, tag_len, tok_buf.data(), static_cast<int32_t>(tok_buf.size()), false, false);
            for (int t = 0; t < count; ++t) {
                if (tok_buf[t] > 0) {
                    banned_tokens.push_back(tok_buf[t]);
                }
            }
        }
    }

    std::sort(banned_tokens.begin(), banned_tokens.end());
    banned_tokens.erase(std::unique(banned_tokens.begin(), banned_tokens.end()), banned_tokens.end());

    if (!banned_tokens.empty()) {
        std::vector<llama_logit_bias> biases;
        biases.reserve(banned_tokens.size());
        for (llama_token id : banned_tokens) {
            biases.push_back({ id, -10000.0f });
        }
        int32_t n_vocab = llama_vocab_n_tokens(vocab);
        llama_sampler_chain_add(smpl, llama_sampler_init_logit_bias(n_vocab, static_cast<int32_t>(biases.size()), biases.data()));
        LOGI("Denk-Modus deaktiviert: %zu Think-Tokens im Sampler gesperrt (Logit-Bias -10000)", biases.size());
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeChat(
        JNIEnv* env,
        jobject /* this */,
        jstring modelPath,
        jstring prompt,
        jboolean disableThinking) {

    const char* nativeModelPath = env->GetStringUTFChars(modelPath, nullptr);
    const char* nativePrompt = env->GetStringUTFChars(prompt, nullptr);

    if (nativeModelPath == nullptr || nativePrompt == nullptr) {
        if (nativeModelPath) env->ReleaseStringUTFChars(modelPath, nativeModelPath);
        if (nativePrompt) env->ReleaseStringUTFChars(prompt, nativePrompt);
        return env->NewStringUTF("Fehler: Ungültige Eingabeparameter.");
    }

    std::string pathStr(nativeModelPath);
    std::string promptStr(nativePrompt);

    env->ReleaseStringUTFChars(modelPath, nativeModelPath);
    env->ReleaseStringUTFChars(prompt, nativePrompt);

    if (pathStr.empty()) {
        return env->NewStringUTF("Fehler: Kein Modellpfad angegeben.");
    }

    if (!file_exists(pathStr)) {
        LOGE("Modelldatei nicht gefunden: %s", pathStr.c_str());
        return env->NewStringUTF(("Fehler: Modelldatei existiert nicht am Pfad: " + pathStr).c_str());
    }

    const llama_vocab* vocab = nullptr;
    std::string formatted_prompt;
    llama_context* ctx = nullptr;

    {
        std::lock_guard<std::mutex> lock(g_model_mutex);

        // Modell synchron in den RAM laden (geteilter Helper, echter Ladevorgang)
        if (!load_model_locked(pathStr)) {
            LOGE("Fehler beim Laden des Modells: %s", pathStr.c_str());
            return env->NewStringUTF("Fehler: GGUF-Modell konnte nicht geladen werden (evtl. nicht genügend RAM oder ungültiges GGUF-Format).");
        }

        vocab = llama_model_get_vocab(g_model);
        if (vocab == nullptr) {
            return env->NewStringUTF("Fehler: Vokabular konnte nicht aus dem Modell gelesen werden.");
        }

        // Avoid double formatting if promptStr is already ChatML formatted (<|im_start|>)
        if (promptStr.find("<|im_start|>") != std::string::npos) {
            formatted_prompt = promptStr;
        } else {
            formatted_prompt = format_chat_prompt(g_model, promptStr);
        }

        // Context setup optimized for mobile (e.g. Snapdragon 8 Elite)
        int hardware_threads = static_cast<int>(std::thread::hardware_concurrency());
        int num_threads = std::min(6, std::max(2, hardware_threads));
        int batch_threads = std::min(8, std::max(4, hardware_threads));

        llama_context_params ctx_params = llama_context_default_params();
        uint32_t model_n_ctx = llama_model_n_ctx_train(g_model);
        uint32_t target_n_ctx = 4096;
        if (model_n_ctx > 0 && model_n_ctx < target_n_ctx) {
            target_n_ctx = model_n_ctx;
        }
        ctx_params.n_ctx = target_n_ctx;
        ctx_params.n_batch = 2048;
        ctx_params.n_ubatch = 512;
        ctx_params.n_threads = num_threads;
        ctx_params.n_threads_batch = batch_threads;

        ctx = llama_init_from_model(g_model, ctx_params);
    }

    if (ctx == nullptr) {
        LOGE("Fehler beim Erstellen des llama_context");
        return env->NewStringUTF("Fehler: Kontext konnte nicht initialisiert werden.");
    }

    // Tokenize prompt
    auto prompt_len = static_cast<int32_t>(formatted_prompt.length());
    int n_prompt_tokens = -llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, nullptr, 0, true, true);
    if (n_prompt_tokens <= 0) {
        n_prompt_tokens = prompt_len + 128;
    }

    std::vector<llama_token> prompt_tokens(n_prompt_tokens);
    n_prompt_tokens = llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()), true, true);
    if (n_prompt_tokens < 0) {
        prompt_tokens.resize(-n_prompt_tokens);
        n_prompt_tokens = llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()), true, true);
    }
    if (n_prompt_tokens <= 0) {
        llama_free(ctx);
        return env->NewStringUTF("Fehler: Tokenisierung des Prompts fehlgeschlagen.");
    }
    prompt_tokens.resize(n_prompt_tokens);

    const int32_t n_prompt = static_cast<int32_t>(prompt_tokens.size());
    const int32_t ctx_n_ctx = static_cast<int32_t>(llama_n_ctx(ctx));
    if (n_prompt > ctx_n_ctx) {
        llama_free(ctx);
        return env->NewStringUTF("Fehler: Prompt-Länge überschreitet das Kontextfenster des Modells.");
    }

    // Evaluate prompt tokens in chunks of n_batch
    const int32_t n_batch = static_cast<int32_t>(llama_n_batch(ctx));
    for (int32_t i = 0; i < n_prompt; i += n_batch) {
        int32_t n_eval = std::min(n_prompt - i, n_batch);
        llama_batch batch = llama_batch_get_one(&prompt_tokens[i], n_eval);
        if (llama_decode(ctx, batch) != 0) {
            llama_free(ctx);
            return env->NewStringUTF("Fehler: Evaluierung des Prompts fehlgeschlagen.");
        }
    }

    // Sampling chain init
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);
    add_thinking_logit_bias_if_disabled(smpl, vocab, disableThinking);
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.95f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string response_text;
    const int max_tokens = 2048;

    for (int i = 0; i < max_tokens; ++i) {
        llama_token id = llama_sampler_sample(smpl, ctx, -1);

        if (llama_vocab_is_eog(vocab, id)) {
            break;
        }

        char piece[256];
        int n_piece = llama_token_to_piece(vocab, id, piece, sizeof(piece), 0, true);
        if (n_piece > 0) {
            response_text.append(piece, n_piece);
        }

        llama_batch next_batch = llama_batch_get_one(&id, 1);
        if (llama_decode(ctx, next_batch) != 0) {
            break;
        }
    }

    llama_sampler_free(smpl);
    llama_free(ctx);

    if (response_text.empty()) {
        response_text = "[Das Modell hat keine Antwort generiert.]";
    }

    return env->NewStringUTF(response_text.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeChatStream(
        JNIEnv* env,
        jobject /* this */,
        jstring modelPath,
        jstring prompt,
        jobject callback,
        jboolean disableThinking) {

    if (callback == nullptr) return;

    jclass callbackClass = env->GetObjectClass(callback);
    jmethodID onTokenMethod = env->GetMethodID(callbackClass, "onToken", "(Ljava/lang/Object;)V");
    jmethodID onCompleteMethod = env->GetMethodID(callbackClass, "onComplete", "()V");
    jmethodID onErrorMethod = env->GetMethodID(callbackClass, "onError", "(Ljava/lang/String;)V");

    auto sendError = [&](const std::string& err) {
        jstring jerr = env->NewStringUTF(err.c_str());
        env->CallVoidMethod(callback, onErrorMethod, jerr);
        env->DeleteLocalRef(jerr);
    };

    const char* nativeModelPath = env->GetStringUTFChars(modelPath, nullptr);
    const char* nativePrompt = env->GetStringUTFChars(prompt, nullptr);

    if (nativeModelPath == nullptr || nativePrompt == nullptr) {
        if (nativeModelPath) env->ReleaseStringUTFChars(modelPath, nativeModelPath);
        if (nativePrompt) env->ReleaseStringUTFChars(prompt, nativePrompt);
        sendError("Fehler: Ungültige Eingabeparameter.");
        return;
    }

    std::string pathStr(nativeModelPath);
    std::string promptStr(nativePrompt);

    env->ReleaseStringUTFChars(modelPath, nativeModelPath);
    env->ReleaseStringUTFChars(prompt, nativePrompt);

    if (pathStr.empty()) {
        sendError("Fehler: Kein Modellpfad angegeben.");
        return;
    }

    if (!file_exists(pathStr)) {
        LOGE("Modelldatei nicht gefunden: %s", pathStr.c_str());
        sendError("Fehler: Modelldatei existiert nicht am Pfad: " + pathStr);
        return;
    }

    const llama_vocab* vocab = nullptr;
    std::string formatted_prompt;
    llama_context* ctx = nullptr;

    {
        std::lock_guard<std::mutex> lock(g_model_mutex);

        // Modell synchron in den RAM laden (geteilter Helper, echter Ladevorgang)
        if (!load_model_locked(pathStr)) {
            LOGE("Fehler beim Laden des Modells: %s", pathStr.c_str());
            sendError("Fehler: GGUF-Modell konnte nicht geladen werden (evtl. nicht genügend RAM oder ungültiges GGUF-Format).");
            return;
        }

        vocab = llama_model_get_vocab(g_model);
        if (vocab == nullptr) {
            sendError("Fehler: Vokabular konnte nicht aus dem Modell gelesen werden.");
            return;
        }

        // Avoid double formatting if promptStr is already ChatML formatted (<|im_start|>)
        if (promptStr.find("<|im_start|>") != std::string::npos) {
            formatted_prompt = promptStr;
        } else {
            formatted_prompt = format_chat_prompt(g_model, promptStr);
        }

        // Context setup optimized for mobile (e.g. Snapdragon 8 Elite)
        int hardware_threads = static_cast<int>(std::thread::hardware_concurrency());
        int num_threads = std::min(6, std::max(2, hardware_threads));
        int batch_threads = std::min(8, std::max(4, hardware_threads));

        llama_context_params ctx_params = llama_context_default_params();
        uint32_t model_n_ctx = llama_model_n_ctx_train(g_model);
        uint32_t target_n_ctx = 4096;
        if (model_n_ctx > 0 && model_n_ctx < target_n_ctx) {
            target_n_ctx = model_n_ctx;
        }
        ctx_params.n_ctx = target_n_ctx;
        ctx_params.n_batch = 2048;
        ctx_params.n_ubatch = 512;
        ctx_params.n_threads = num_threads;
        ctx_params.n_threads_batch = batch_threads;

        ctx = llama_init_from_model(g_model, ctx_params);
    }

    if (ctx == nullptr) {
        LOGE("Fehler beim Erstellen des llama_context");
        sendError("Fehler: Kontext konnte nicht initialisiert werden.");
        return;
    }

    // Tokenize prompt
    auto prompt_len = static_cast<int32_t>(formatted_prompt.length());
    int n_prompt_tokens = -llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, nullptr, 0, true, true);
    if (n_prompt_tokens <= 0) {
        n_prompt_tokens = prompt_len + 128;
    }

    std::vector<llama_token> prompt_tokens(n_prompt_tokens);
    n_prompt_tokens = llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()), true, true);
    if (n_prompt_tokens < 0) {
        prompt_tokens.resize(-n_prompt_tokens);
        n_prompt_tokens = llama_tokenize(vocab, formatted_prompt.c_str(), prompt_len, prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()), true, true);
    }
    if (n_prompt_tokens <= 0) {
        llama_free(ctx);
        sendError("Fehler: Tokenisierung des Prompts fehlgeschlagen.");
        return;
    }
    prompt_tokens.resize(n_prompt_tokens);

    const int32_t n_prompt = static_cast<int32_t>(prompt_tokens.size());
    const int32_t ctx_n_ctx = static_cast<int32_t>(llama_n_ctx(ctx));
    if (n_prompt > ctx_n_ctx) {
        llama_free(ctx);
        sendError("Fehler: Prompt-Länge (" + std::to_string(n_prompt) + " Tokens) überschreitet das Kontextfenster (" + std::to_string(ctx_n_ctx) + " Tokens).");
        return;
    }

    auto t_start_prefill = std::chrono::high_resolution_clock::now();

    // Evaluate prompt tokens in chunks of n_batch
    const int32_t n_batch = static_cast<int32_t>(llama_n_batch(ctx));
    for (int32_t i = 0; i < n_prompt; i += n_batch) {
        int32_t n_eval = std::min(n_prompt - i, n_batch);
        llama_batch batch = llama_batch_get_one(&prompt_tokens[i], n_eval);
        if (llama_decode(ctx, batch) != 0) {
            llama_free(ctx);
            sendError("Fehler: Evaluierung des Prompts fehlgeschlagen.");
            return;
        }
    }

    auto t_end_prefill = std::chrono::high_resolution_clock::now();
    double prefill_sec = std::chrono::duration<double>(t_end_prefill - t_start_prefill).count();
    LOGI("Prompt-Prefill beendet: %d Tokens in %.3f s (%.1f Tokens/s)", n_prompt, prefill_sec, prefill_sec > 0 ? n_prompt / prefill_sec : 0);

    // Sampling chain init
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);
    add_thinking_logit_bias_if_disabled(smpl, vocab, disableThinking);
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.95f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    const int max_tokens = 2048;
    int generated_count = 0;
    auto t_start = std::chrono::high_resolution_clock::now();

    for (int i = 0; i < max_tokens; ++i) {
        llama_token id = llama_sampler_sample(smpl, ctx, -1);

        if (llama_vocab_is_eog(vocab, id)) {
            break;
        }

        char piece[256];
        int n_piece = llama_token_to_piece(vocab, id, piece, sizeof(piece), 0, true);
        if (n_piece > 0) {
            jbyteArray jbyteArray = env->NewByteArray(n_piece);
            if (jbyteArray != nullptr) {
                env->SetByteArrayRegion(jbyteArray, 0, n_piece, reinterpret_cast<const jbyte*>(piece));
                env->CallVoidMethod(callback, onTokenMethod, jbyteArray);
                env->DeleteLocalRef(jbyteArray);

                if (env->ExceptionCheck()) {
                    LOGE("JNI Exception occurred during onToken callback, aborting generation.");
                    env->ExceptionClear();
                    break;
                }
                generated_count++;
            }
        }

        llama_batch next_batch = llama_batch_get_one(&id, 1);
        if (llama_decode(ctx, next_batch) != 0) {
            break;
        }
    }

    auto t_end = std::chrono::high_resolution_clock::now();
    double elapsed_sec = std::chrono::duration<double>(t_end - t_start).count();
    if (elapsed_sec > 0) {
        LOGI("Inferenz beendet: %d Tokens in %.2f s (%.2f T/s)", generated_count, elapsed_sec, generated_count / elapsed_sec);
    }

    llama_sampler_free(smpl);
    llama_free(ctx);

    if (generated_count == 0) {
        jstring jpiece = env->NewStringUTF("[Das Modell hat keine Antwort generiert.]");
        env->CallVoidMethod(callback, onTokenMethod, jpiece);
        env->DeleteLocalRef(jpiece);
    }

    if (!env->ExceptionCheck()) {
        env->CallVoidMethod(callback, onCompleteMethod);
    } else {
        env->ExceptionClear();
    }
}

// =============================================================================
// nativeGetMemoryStats: das llama.cpp-Aequivalent zu "ollama ps" - echte Werte:
// - tensorBytes: exakte Groesse aller Modell-Tensoren in Bytes (llama_model_size)
// - paramCount: echte Parameteranzahl (llama_model_n_params)
// - nCtxTrain: Kontextlaenge des Modells
// - processVmRssKb: echter residenter Prozess-RAM inkl. gemappter Modell-Datei
// - processVmHwmKb: hoechster jemals gemessener RAM-Wert (High-Water-Mark)
// =============================================================================
extern "C" JNIEXPORT jstring JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeGetMemoryStats(
        JNIEnv* env,
        jobject /* this */) {

    std::lock_guard<std::mutex> lock(g_model_mutex);

    std::string json = "{";
    json += "\"loaded\":" + std::string(g_model != nullptr ? "true" : "false");
    if (g_model != nullptr) {
        json += ",\"tensorBytes\":" + std::to_string((long long)llama_model_size(g_model));
        json += ",\"paramCount\":" + std::to_string((long long)llama_model_n_params(g_model));
        json += ",\"nCtxTrain\":" + std::to_string((long long)llama_model_n_ctx_train(g_model));
        json += ",\"ftype\":" + std::to_string((int)llama_model_ftype(g_model));
        json += ",\"nGpuLayers\":0"; // CPU inference on Android
    }
    json += ",\"processVmRssKb\":" + std::to_string(read_proc_status_kb("VmRSS"));
    json += ",\"processVmHwmKb\":" + std::to_string(read_proc_status_kb("VmHWM"));
    json += "}";
    return env->NewStringUTF(json.c_str());
}

// =============================================================================
// nativeEnsureModelLoaded: laedt das Modell SOFORT wirklich in den RAM,
// unabhaengig vom ersten Chat (llama_model_load_from_file).
// =============================================================================
extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeEnsureModelLoaded(
        JNIEnv* env,
        jobject /* this */,
        jstring modelPath) {

    if (modelPath == nullptr) return JNI_FALSE;
    const char* nativePath = env->GetStringUTFChars(modelPath, nullptr);
    if (nativePath == nullptr) return JNI_FALSE;

    std::string pathStr(nativePath);
    env->ReleaseStringUTFChars(modelPath, nativePath);

    if (pathStr.empty() || !file_exists(pathStr)) {
        LOGE("nativeEnsureModelLoaded: Datei nicht gefunden: %s", pathStr.c_str());
        return JNI_FALSE;
    }

    std::lock_guard<std::mutex> lock(g_model_mutex);
    return load_model_locked(pathStr) ? JNI_TRUE : JNI_FALSE;
}

// =============================================================================
// nativeUnloadModel: gibt das Modell WIRKLICH aus dem RAM frei (llama_model_free).
// =============================================================================
extern "C" JNIEXPORT void JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeUnloadModel(
        JNIEnv* /*env*/, jobject /*this*/) {

    std::lock_guard<std::mutex> lock(g_model_mutex);
    unload_model_locked();
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_jarvis_engine_LlamaCppChatEngine_nativeForceUnloadModel(
        JNIEnv* /*env*/, jclass /*clazz*/) {

    std::lock_guard<std::mutex> lock(g_model_mutex);
    unload_model_locked();
}
