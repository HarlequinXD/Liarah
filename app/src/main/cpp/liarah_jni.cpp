// Liarah native inference engine — a thin, robust JNI layer over llama.cpp.
//
// Design notes
//  * Two KV-cache sequences share one context:
//      seq 0 = the live conversation with Liarah
//      seq 1 = background "thinking" (note taking, story summaries)
//    Each sequence remembers which tokens are already in the cache, so a new
//    prompt only has to process the part that changed (prefix caching). That
//    keeps replies fast even with a long system prompt + history.
//  * Strings cross the JNI boundary as real UTF-8 byte arrays (not Java's
//    "modified UTF-8"), so emoji and non-latin text survive intact.
//  * Streaming tokens are emitted only on complete UTF-8 boundaries.

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <string>
#include <vector>

#include "llama.h"
#include "ggml-backend.h"

#define TAG "LiarahNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

constexpr int N_SEQ = 2;

llama_model   * g_model = nullptr;
llama_context * g_ctx   = nullptr;
llama_batch_ext * g_batch = nullptr;
int g_n_batch = 512;
std::vector<llama_token> g_cache[N_SEQ];
std::atomic<bool> g_stop{false};
bool g_backends_loaded = false;
bool g_recurrent = false; // hybrid/recurrent models (e.g. Qwen 3.5) can't freely roll back their memory

// For recurrent/hybrid models: a snapshot of the chat sequence taken right after the
// last prompt was processed, so the next turn can resume from it instead of starting over.
std::vector<uint8_t>     g_ckpt;
std::vector<llama_token> g_ckpt_tokens;

void log_cb(enum ggml_log_level level, const char * text, void *) {
    if (level >= GGML_LOG_LEVEL_WARN) {
        __android_log_print(level >= GGML_LOG_LEVEL_ERROR ? ANDROID_LOG_ERROR : ANDROID_LOG_WARN, TAG, "%s", text);
    }
}

std::string bytes_to_string(JNIEnv * env, jbyteArray arr) {
    if (!arr) return {};
    const jsize n = env->GetArrayLength(arr);
    std::string s(static_cast<size_t>(n), '\0');
    if (n > 0) env->GetByteArrayRegion(arr, 0, n, reinterpret_cast<jbyte *>(&s[0]));
    return s;
}

jbyteArray string_to_bytes(JNIEnv * env, const std::string & s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    if (arr && !s.empty()) {
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte *>(s.data()));
    }
    return arr;
}

// number of leading bytes of `s` that form complete UTF-8 sequences
size_t utf8_complete_prefix(const std::string & s) {
    size_t i = 0, last_ok = 0;
    const size_t n = s.size();
    while (i < n) {
        const unsigned char c = static_cast<unsigned char>(s[i]);
        size_t len = 1;
        if      (c < 0x80)           len = 1;
        else if ((c >> 5) == 0x6)    len = 2;
        else if ((c >> 4) == 0xE)    len = 3;
        else if ((c >> 3) == 0x1E)   len = 4;
        else                         len = 1; // stray continuation byte: pass through
        if (i + len > n) break;
        i += len;
        last_ok = i;
    }
    return last_ok;
}

std::vector<llama_token> tokenize(const std::string & text, bool allow_bos) {
    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    int n = -llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()), nullptr, 0, false, true);
    if (n <= 0) return {};
    std::vector<llama_token> toks(static_cast<size_t>(n));
    if (llama_tokenize(vocab, text.data(), static_cast<int32_t>(text.size()), toks.data(), n, false, true) < 0) {
        return {};
    }
    // the chat template may already contain the BOS text; only add it if missing
    if (allow_bos && llama_vocab_get_add_bos(vocab)) {
        const llama_token bos = llama_vocab_bos(vocab);
        if (bos != LLAMA_TOKEN_NULL && (toks.empty() || toks[0] != bos)) {
            toks.insert(toks.begin(), bos);
        }
    }
    return toks;
}

// decode tokens[start..end) into `seq` at positions starting at `pos0`; logits for the last one only if want_logits
int decode_range(const std::vector<llama_token> & tokens, size_t start, size_t end, int seq, llama_pos pos0, bool want_logits) {
    size_t i = start;
    llama_pos pos = pos0;
    while (i < end) {
        const size_t chunk = std::min(static_cast<size_t>(g_n_batch), end - i);
        llama_batch_ext_clear(g_batch);
        int32_t last_idx = -1;
        for (size_t k = 0; k < chunk; ++k) {
            const int32_t idx = llama_batch_ext_add_token(g_batch, seq, tokens[i + k]);
            if (idx < 0) return -10;
            llama_batch_ext_set_pos(g_batch, idx, &pos);
            ++pos;
            last_idx = idx;
        }
        const bool is_last_chunk = (i + chunk == end);
        if (is_last_chunk && want_logits) {
            llama_batch_ext_set_output_logits(g_batch, last_idx, true);
        }
        const int ret = llama_process(g_ctx, LLAMA_PROCESS_TYPE_DECODE, g_batch);
        if (ret != 0) return ret;
        i += chunk;
    }
    return 0;
}

void free_all() {
    if (g_batch) { llama_batch_ext_free(g_batch); g_batch = nullptr; }
    if (g_ctx)   { llama_free(g_ctx);              g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model);      g_model = nullptr; }
    for (auto & c : g_cache) c.clear();
    g_ckpt.clear();
    g_ckpt_tokens.clear();
}

void save_checkpoint(int seq, const std::vector<llama_token> & tokens) {
    const size_t size = llama_state_seq_get_size(g_ctx, seq);
    if (size == 0 || size > (size_t) 512 * 1024 * 1024) { g_ckpt.clear(); g_ckpt_tokens.clear(); return; }
    g_ckpt.resize(size);
    const size_t got = llama_state_seq_get_data(g_ctx, g_ckpt.data(), size, seq);
    if (got == 0) { g_ckpt.clear(); g_ckpt_tokens.clear(); return; }
    g_ckpt.resize(got);
    g_ckpt_tokens = tokens;
}

bool restore_checkpoint(int seq) {
    if (g_ckpt.empty()) return false;
    llama_memory_seq_rm(llama_get_memory(g_ctx), seq, -1, -1);
    if (llama_state_seq_set_data(g_ctx, g_ckpt.data(), g_ckpt.size(), seq) == 0) {
        llama_memory_seq_rm(llama_get_memory(g_ctx), seq, -1, -1);
        return false;
    }
    return true;
}

} // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_init(JNIEnv * env, jobject, jstring nativeLibDir) {
    if (g_backends_loaded) return;
    llama_log_set(log_cb, nullptr);
    const char * dir = env->GetStringUTFChars(nativeLibDir, nullptr);
    LOGI("loading ggml backends from %s", dir);
    ggml_backend_load_all_from_path(dir);
    env->ReleaseStringUTFChars(nativeLibDir, dir);
    llama_backend_init();
    g_backends_loaded = true;
}

JNIEXPORT jboolean JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_load(JNIEnv * env, jobject, jstring jpath, jint nCtx, jint nThreads) {
    free_all();
    const char * path = env->GetStringUTFChars(jpath, nullptr);
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, mp);
    env->ReleaseStringUTFChars(jpath, path);
    if (!g_model) { LOGE("model load failed"); return JNI_FALSE; }

    llama_context_params cp = llama_context_default_params();
    int ctx_size = nCtx > 0 ? nCtx : 4096;
    const int trained = llama_model_n_ctx_train(g_model);
    if (trained > 0 && ctx_size > trained) ctx_size = trained;
    cp.n_ctx           = static_cast<uint32_t>(ctx_size);
    cp.n_batch         = static_cast<uint32_t>(g_n_batch);
    cp.n_ubatch        = static_cast<uint32_t>(g_n_batch);
    cp.n_seq_max       = N_SEQ;
    cp.kv_unified      = true;
    cp.n_threads       = std::max(1, static_cast<int>(nThreads));
    cp.n_threads_batch = std::max(1, static_cast<int>(nThreads));
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) { LOGE("context init failed"); free_all(); return JNI_FALSE; }

    g_batch = llama_batch_ext_init(g_ctx);
    if (!g_batch) { LOGE("batch init failed"); free_all(); return JNI_FALSE; }
    g_recurrent = llama_model_is_recurrent(g_model) || llama_model_is_hybrid(g_model);
    LOGI("model ready: ctx=%d threads=%d", ctx_size, static_cast<int>(nThreads));
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_unload(JNIEnv *, jobject) {
    free_all();
}

JNIEXPORT jint JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_contextSize(JNIEnv *, jobject) {
    return g_ctx ? static_cast<jint>(llama_n_ctx(g_ctx)) : 0;
}

JNIEXPORT jbyteArray JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_modelDescription(JNIEnv * env, jobject) {
    if (!g_model) return string_to_bytes(env, "");
    char buf[256];
    const int n = llama_model_desc(g_model, buf, sizeof(buf));
    return string_to_bytes(env, std::string(buf, n > 0 ? static_cast<size_t>(n) : 0));
}

// Formats a chat with the model's own template. Returns null if the template is unsupported.
JNIEXPORT jbyteArray JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_formatChat(JNIEnv * env, jobject, jobjectArray roles, jobjectArray contents, jboolean addAssistant) {
    if (!g_model) return nullptr;
    const char * tmpl = llama_model_chat_template(g_model, nullptr);
    if (!tmpl) return nullptr;

    const jsize n = env->GetArrayLength(roles);
    std::vector<std::string> r(static_cast<size_t>(n)), c(static_cast<size_t>(n));
    std::vector<llama_chat_message> msgs(static_cast<size_t>(n));
    size_t total = 0;
    for (jsize i = 0; i < n; ++i) {
        auto * jr = static_cast<jbyteArray>(env->GetObjectArrayElement(roles, i));
        auto * jc = static_cast<jbyteArray>(env->GetObjectArrayElement(contents, i));
        r[i] = bytes_to_string(env, jr);
        c[i] = bytes_to_string(env, jc);
        env->DeleteLocalRef(jr);
        env->DeleteLocalRef(jc);
        total += r[i].size() + c[i].size();
    }
    for (jsize i = 0; i < n; ++i) msgs[i] = { r[i].c_str(), c[i].c_str() };

    std::vector<char> buf(total * 2 + 1024);
    int32_t len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), addAssistant, buf.data(), static_cast<int32_t>(buf.size()));
    if (len > static_cast<int32_t>(buf.size())) {
        buf.resize(static_cast<size_t>(len) + 1);
        len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), addAssistant, buf.data(), static_cast<int32_t>(buf.size()));
    }
    if (len < 0) return nullptr;
    return string_to_bytes(env, std::string(buf.data(), static_cast<size_t>(len)));
}

JNIEXPORT jint JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_countTokens(JNIEnv * env, jobject, jbyteArray text) {
    if (!g_model) return -1;
    return static_cast<jint>(tokenize(bytes_to_string(env, text), false).size());
}

JNIEXPORT void JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_stop(JNIEnv *, jobject) {
    g_stop.store(true);
}

JNIEXPORT void JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_clearSeq(JNIEnv *, jobject, jint seq) {
    if (!g_ctx || seq < 0 || seq >= N_SEQ) return;
    llama_memory_seq_rm(llama_get_memory(g_ctx), seq, -1, -1);
    g_cache[seq].clear();
    if (seq == 0) { g_ckpt.clear(); g_ckpt_tokens.clear(); }
}

// Generates a completion for a fully formatted prompt.
// Returns the number of generated tokens (>= 0) or a negative error code:
//   -1 not loaded, -2 tokenize failed, -3 prompt too long, -4 decode failed
JNIEXPORT jint JNICALL
Java_com_harlequinxd_liarah_engine_LlamaNative_generate(
        JNIEnv * env, jobject,
        jint seq, jbyteArray jprompt, jint maxTokens,
        jfloat temp, jfloat topP, jfloat minP, jint topK, jfloat repeatPenalty, jfloat presencePenalty, jfloat dryMultiplier,
        jobject callback) {
    if (!g_ctx || !g_model || !g_batch) return -1;
    if (seq < 0 || seq >= N_SEQ) return -1;
    g_stop.store(false);

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onToken = env->GetMethodID(cbClass, "onToken", "([B)Z");
    if (!onToken) return -1;

    const llama_vocab * vocab = llama_model_get_vocab(g_model);
    llama_memory_t mem = llama_get_memory(g_ctx);
    const int n_ctx = static_cast<int>(llama_n_ctx(g_ctx));

    std::vector<llama_token> prompt = tokenize(bytes_to_string(env, jprompt), true);
    if (prompt.empty()) return -2;

    // other sequences share the unified cache, so budget against what is free for us
    int other_used = 0;
    for (int s = 0; s < N_SEQ; ++s) if (s != seq) other_used += static_cast<int>(g_cache[s].size());
    if (static_cast<int>(prompt.size()) + 8 > n_ctx - other_used) {
        // try to make room by dropping the background sequence
        if (seq == 0 && !g_cache[1].empty()) {
            llama_memory_seq_rm(mem, 1, -1, -1);
            g_cache[1].clear();
            other_used = 0;
        }
        if (static_cast<int>(prompt.size()) + 8 > n_ctx - other_used) return -3;
    }

    // reuse the longest common prefix already in the cache
    std::vector<llama_token> & cache = g_cache[seq];
    size_t keep = 0;
    while (keep < cache.size() && keep < prompt.size() && cache[keep] == prompt[keep]) ++keep;
    if (keep == prompt.size()) --keep; // always re-evaluate the last token to get fresh logits
    if (keep < cache.size() && !llama_memory_seq_rm(mem, seq, static_cast<llama_pos>(keep), -1)) {
        // can't roll back (recurrent state): resume from the checkpoint if it is a prefix of the new prompt
        bool restored = false;
        const size_t ck = g_ckpt_tokens.size();
        if (seq == 0 && ck > 0 && ck < prompt.size() &&
            std::equal(g_ckpt_tokens.begin(), g_ckpt_tokens.end(), prompt.begin()) && restore_checkpoint(seq)) {
            keep = ck;
            restored = true;
        }
        if (!restored) {
            llama_memory_seq_rm(mem, seq, -1, -1);
            keep = 0;
        }
    }
    cache.assign(prompt.begin(), prompt.begin() + static_cast<long>(keep));

    int ret = decode_range(prompt, keep, prompt.size(), seq, static_cast<llama_pos>(keep), true);
    if (ret != 0) {
        LOGE("prompt decode failed: %d", ret);
        llama_memory_seq_rm(mem, seq, -1, -1);
        cache.clear();
        return -4;
    }
    cache = prompt;
    if (seq == 0 && g_recurrent) save_checkpoint(seq, prompt);

    // Sampler chain tuned for long, natural roleplay without loops:
    //   top-k -> repetition/presence penalties -> DRY (kills repeated phrases) -> top-p -> min-p -> temperature -> sample
    llama_sampler * smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(topK > 0 ? topK : 40));
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(llama_vocab_n_tokens(vocab), 256,
            repeatPenalty > 0 ? repeatPenalty : 1.05f, 0.0f, presencePenalty));
    if (dryMultiplier > 0.0f) {
        static const char * breakers[] = { "\n", ":", "\"", "*" };
        llama_sampler_chain_add(smpl, llama_sampler_init_dry(vocab, dryMultiplier, 1.75f, 2, 1024,
                breakers, sizeof(breakers) / sizeof(breakers[0])));
    }
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(topP > 0 ? topP : 0.95f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_min_p(minP >= 0 ? minP : 0.05f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    // let the penalty + DRY samplers see recent conversation so she doesn't echo earlier replies
    const size_t tail = std::min<size_t>(prompt.size(), 1024);
    for (size_t i = prompt.size() - tail; i < prompt.size(); ++i) llama_sampler_accept(smpl, prompt[i]);

    std::string pending;
    int generated = 0;
    while (generated < maxTokens && !g_stop.load()) {
        if (static_cast<int>(cache.size()) + other_used + 1 >= n_ctx) break;

        const llama_token tok = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, tok)) break;

        char buf[256];
        const int n = llama_token_to_piece(vocab, tok, buf, sizeof(buf), 0, false);
        if (n > 0) pending.append(buf, static_cast<size_t>(n));

        std::vector<llama_token> one{tok};
        ret = decode_range(one, 0, 1, seq, static_cast<llama_pos>(cache.size()), true);
        if (ret != 0) { LOGE("token decode failed: %d", ret); break; }
        cache.push_back(tok);
        ++generated;

        const size_t ok = utf8_complete_prefix(pending);
        if (ok > 0) {
            jbyteArray piece = string_to_bytes(env, pending.substr(0, ok));
            const jboolean keep_going = env->CallBooleanMethod(callback, onToken, piece);
            env->DeleteLocalRef(piece);
            pending.erase(0, ok);
            if (env->ExceptionCheck()) { env->ExceptionClear(); break; }
            if (!keep_going) break;
        }
    }
    if (!pending.empty()) {
        jbyteArray piece = string_to_bytes(env, pending);
        env->CallBooleanMethod(callback, onToken, piece);
        env->DeleteLocalRef(piece);
        if (env->ExceptionCheck()) env->ExceptionClear();
    }
    llama_sampler_free(smpl);
    return generated;
}

} // extern "C"
