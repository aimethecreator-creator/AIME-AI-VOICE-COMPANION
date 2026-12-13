#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>
#include <cstring>

#include "llama.h"

#define LOG_TAG "AimeLlamaJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct LlamaEngineHandle {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    std::mutex mutex;
    std::atomic<bool> abort_requested{false};
};

std::once_flag g_backend_init_flag;

void ensureBackendInit() {
    std::call_once(g_backend_init_flag, []() {
        llama_backend_init();
        LOGI("llama_backend_init completed");
    });
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_example_ai_llama_LlamaCppNative_nativeLoadModel(
        JNIEnv * env,
        jobject /* thiz */,
        jstring jModelPath,
        jint nCtx,
        jint nThreads,
        jint nBatch,
        jboolean useMmap) {
    ensureBackendInit();

    const char * modelPath = env->GetStringUTFChars(jModelPath, nullptr);
    if (!modelPath) {
        return 0;
    }

    llama_model_params modelParams = llama_model_default_params();
    modelParams.n_gpu_layers = 0; // CPU inference for 2GB RAM stability
    modelParams.use_mmap = (useMmap == JNI_TRUE);
    modelParams.use_mlock = false; // Never lock pages on 2GB RAM

    llama_model * model = llama_model_load_from_file(modelPath, modelParams);
    env->ReleaseStringUTFChars(jModelPath, modelPath);

    if (!model) {
        LOGE("Failed to load GGUF model");
        return 0;
    }

    llama_context_params ctxParams = llama_context_default_params();
    ctxParams.n_ctx = static_cast<uint32_t>(nCtx > 128 ? nCtx : 512);
    ctxParams.n_batch = static_cast<uint32_t>(nBatch > 32 ? nBatch : 128);
    ctxParams.n_threads = nThreads > 0 ? nThreads : 4;
    ctxParams.n_threads_batch = nThreads > 0 ? nThreads : 4;

    llama_context * ctx = llama_init_from_model(model, ctxParams);
    if (!ctx) {
        LOGE("Failed to create llama_context");
        llama_model_free(model);
        return 0;
    }

    auto * handle = new LlamaEngineHandle();
    handle->model = model;
    handle->ctx = ctx;
    LOGI("Loaded llama.cpp context: n_ctx=%u, threads=%d, mmap=%d",
         ctxParams.n_ctx, ctxParams.n_threads, modelParams.use_mmap ? 1 : 0);
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT void JNICALL
Java_com_example_ai_llama_LlamaCppNative_nativeRelease(
        JNIEnv * /* env */,
        jobject /* thiz */,
        jlong ptr) {
    if (ptr == 0) return;
    auto * handle = reinterpret_cast<LlamaEngineHandle *>(ptr);
    handle->abort_requested.store(true);
    std::lock_guard<std::mutex> lock(handle->mutex);
    if (handle->ctx) {
        llama_free(handle->ctx);
        handle->ctx = nullptr;
    }
    if (handle->model) {
        llama_model_free(handle->model);
        handle->model = nullptr;
    }
    delete handle;
    LOGI("Released llama.cpp model and context");
}

JNIEXPORT void JNICALL
Java_com_example_ai_llama_LlamaCppNative_nativeAbort(
        JNIEnv * /* env */,
        jobject /* thiz */,
        jlong ptr) {
    if (ptr == 0) return;
    auto * handle = reinterpret_cast<LlamaEngineHandle *>(ptr);
    handle->abort_requested.store(true);
}

JNIEXPORT jstring JNICALL
Java_com_example_ai_llama_LlamaCppNative_nativeGenerate(
        JNIEnv * env,
        jobject /* thiz */,
        jlong ptr,
        jstring jPrompt,
        jint maxTokens,
        jfloat temperature,
        jobject callback) {
    if (ptr == 0) {
        return env->NewStringUTF("");
    }
    auto * handle = reinterpret_cast<LlamaEngineHandle *>(ptr);
    std::lock_guard<std::mutex> lock(handle->mutex);
    handle->abort_requested.store(false);

    if (!handle->model || !handle->ctx) {
        return env->NewStringUTF("");
    }

    const char * promptCStr = env->GetStringUTFChars(jPrompt, nullptr);
    std::string prompt(promptCStr ? promptCStr : "");
    if (promptCStr) env->ReleaseStringUTFChars(jPrompt, promptCStr);

    const llama_vocab * vocab = llama_model_get_vocab(handle->model);
    const int nPromptEstimate = static_cast<int>(prompt.size()) + 16;
    std::vector<llama_token> tokens(nPromptEstimate);
    int nTokens = llama_tokenize(
        vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        tokens.data(),
        static_cast<int32_t>(tokens.size()),
        true,
        true
    );
    if (nTokens < 0) {
        tokens.resize(-nTokens);
        nTokens = llama_tokenize(
            vocab,
            prompt.c_str(),
            static_cast<int32_t>(prompt.size()),
            tokens.data(),
            static_cast<int32_t>(tokens.size()),
            true,
            true
        );
    }
    if (nTokens <= 0) {
        return env->NewStringUTF("");
    }
    tokens.resize(nTokens);

    const uint32_t nCtx = llama_n_ctx(handle->ctx);
    if (tokens.size() >= nCtx) {
        const size_t keep = nCtx > 64 ? nCtx - 64 : nCtx / 2;
        tokens.erase(tokens.begin(), tokens.end() - keep);
    }

    llama_memory_clear(llama_get_memory(handle->ctx), true);

    llama_batch batch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    if (llama_decode(handle->ctx, batch) != 0) {
        LOGE("llama_decode failed on prompt evaluation");
        return env->NewStringUTF("");
    }

    auto sparams = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.90f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(temperature > 0.01f ? temperature : 0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    jclass cbClass = callback ? env->GetObjectClass(callback) : nullptr;
    jmethodID onTokenMethod = cbClass ? env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V") : nullptr;

    std::string generated;
    int nPredict = maxTokens > 0 ? maxTokens : 160;
    const int remainingCtx = static_cast<int>(nCtx) - static_cast<int>(tokens.size()) - 2;
    if (remainingCtx < nPredict) {
        nPredict = remainingCtx > 0 ? remainingCtx : 0;
    }

    for (int i = 0; i < nPredict; ++i) {
        if (handle->abort_requested.load()) {
            break;
        }
        llama_token nextToken = llama_sampler_sample(sampler, handle->ctx, -1);
        if (llama_vocab_is_eog(vocab, nextToken)) {
            break;
        }

        char pieceBuf[256];
        int pieceLen = llama_token_to_piece(vocab, nextToken, pieceBuf, sizeof(pieceBuf), 0, true);
        if (pieceLen > 0) {
            std::string piece(pieceBuf, pieceLen);
            generated += piece;
            if (callback && onTokenMethod) {
                jstring jPiece = env->NewStringUTF(piece.c_str());
                env->CallVoidMethod(callback, onTokenMethod, jPiece);
                env->DeleteLocalRef(jPiece);
            }
        }

        llama_batch nextBatch = llama_batch_get_one(&nextToken, 1);
        if (llama_decode(handle->ctx, nextBatch) != 0) {
            LOGE("llama_decode failed during token generation");
            break;
        }
    }

    if (cbClass) env->DeleteLocalRef(cbClass);
    llama_sampler_free(sampler);
    return env->NewStringUTF(generated.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_ai_llama_LlamaCppNative_nativeGetSystemInfo(
        JNIEnv * env,
        jobject /* thiz */) {
    return env->NewStringUTF(llama_print_system_info());
}

} // extern "C"
