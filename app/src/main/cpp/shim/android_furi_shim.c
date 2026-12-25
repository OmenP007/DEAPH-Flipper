#include <android/log.h>
#include <errno.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <unistd.h>

#include <core/check.h>
#include <core/common_defines.h>
#include <core/log.h>
#include <core/string.h>
#include <furi_hal.h>
#include <infrared_transmit.h>
#include <storage/storage.h>

#define ANDROID_SHIM_TAG "DeaphFlipperCore"

static pthread_mutex_t g_critical_mutex = PTHREAD_MUTEX_INITIALIZER;
static FuriLogLevel g_log_level = FuriLogLevelInfo;
static char g_storage_root[512] = "/data/local/tmp/deaph_flipper";

struct Storage {
    int reserved;
};

static Storage g_storage_instance = {.reserved = 0};

struct File {
    FILE* fp;
    FS_Error last_error;
    bool is_open;
};

void furi_android_set_storage_root(const char* root_path) {
    if(root_path && root_path[0] != '\0') {
        snprintf(g_storage_root, sizeof(g_storage_root), "%s", root_path);
    }
}

const char* furi_android_get_storage_root(void) {
    return g_storage_root;
}

__FuriCriticalInfo __furi_critical_enter(void) {
    pthread_mutex_lock(&g_critical_mutex);
    __FuriCriticalInfo info = {.isrm = 0, .from_isr = false, .kernel_running = true};
    return info;
}

void __furi_critical_exit(__FuriCriticalInfo info) {
    (void)info;
    pthread_mutex_unlock(&g_critical_mutex);
}

void __furi_crash_implementation(const char* message) {
    const char* safe_msg = "furi_check failed";
    if(message != __FURI_ASSERT_MESSAGE_FLAG && message != __FURI_CHECK_MESSAGE_FLAG &&
       message != NULL) {
        safe_msg = message;
    }
    __android_log_print(ANDROID_LOG_FATAL, ANDROID_SHIM_TAG, "FURI CRASH: %s", safe_msg);
    abort();
}

void __furi_halt_implementation(const char* message) {
    const char* safe_msg = message ? message : "furi_halt";
    __android_log_print(ANDROID_LOG_FATAL, ANDROID_SHIM_TAG, "FURI HALT: %s", safe_msg);
    abort();
}

static int furi_level_to_android(FuriLogLevel level) {
    switch(level) {
    case FuriLogLevelError:
        return ANDROID_LOG_ERROR;
    case FuriLogLevelWarn:
        return ANDROID_LOG_WARN;
    case FuriLogLevelInfo:
        return ANDROID_LOG_INFO;
    case FuriLogLevelDebug:
        return ANDROID_LOG_DEBUG;
    case FuriLogLevelTrace:
        return ANDROID_LOG_VERBOSE;
    default:
        return ANDROID_LOG_INFO;
    }
}

void furi_log_init(void) {
}

void furi_log_set_level(FuriLogLevel level) {
    g_log_level = level;
}

FuriLogLevel furi_log_get_level(void) {
    return g_log_level;
}

void furi_log_print_format(FuriLogLevel level, const char* tag, const char* format, ...) {
    if(g_log_level == FuriLogLevelNone || (level != FuriLogLevelDefault && level > g_log_level)) {
        return;
    }
    va_list args;
    va_start(args, format);
    __android_log_vprint(furi_level_to_android(level), tag ? tag : ANDROID_SHIM_TAG, format, args);
    va_end(args);
}

void furi_log_print_raw_format(FuriLogLevel level, const char* format, ...) {
    if(g_log_level == FuriLogLevelNone || (level != FuriLogLevelDefault && level > g_log_level)) {
        return;
    }
    va_list args;
    va_start(args, format);
    __android_log_vprint(furi_level_to_android(level), ANDROID_SHIM_TAG, format, args);
    va_end(args);
}

static void resolve_storage_path(const char* path, char* out, size_t out_size) {
    if(!path) {
        out[0] = '\0';
        return;
    }
    const char* prefixes[] = {
        STORAGE_EXT_PATH_PREFIX,
        STORAGE_INT_PATH_PREFIX,
        STORAGE_ANY_PATH_PREFIX,
        STORAGE_APP_DATA_PATH_PREFIX,
        STORAGE_APP_ASSETS_PATH_PREFIX,
    };
    for(size_t i = 0; i < sizeof(prefixes) / sizeof(prefixes[0]); ++i) {
        size_t len = strlen(prefixes[i]);
        if(strncmp(path, prefixes[i], len) == 0 && (path[len] == '/' || path[len] == '\0')) {
            snprintf(out, out_size, "%s%s", g_storage_root, path + len);
            return;
        }
    }
    snprintf(out, out_size, "%s", path);
}

Storage* storage_android_get_instance(void) {
    return &g_storage_instance;
}

File* storage_file_alloc(Storage* storage) {
    (void)storage;
    File* file = calloc(1, sizeof(File));
    if(file) {
        file->last_error = FSE_OK;
    }
    return file;
}

void storage_file_free(File* file) {
    if(!file) return;
    if(file->is_open) {
        storage_file_close(file);
    }
    free(file);
}

bool storage_file_open(
    File* file,
    const char* path,
    FS_AccessMode access_mode,
    FS_OpenMode open_mode) {
    if(!file || !path) return false;
    if(file->is_open) {
        file->last_error = FSE_ALREADY_OPEN;
        return false;
    }

    char resolved[1024];
    resolve_storage_path(path, resolved, sizeof(resolved));

    const char* mode = "rb";
    bool write_requested = (access_mode & FSAM_WRITE) != 0;
    bool read_requested = (access_mode & FSAM_READ) != 0;

    if(open_mode == FSOM_CREATE_ALWAYS) {
        mode = read_requested ? "w+b" : "wb";
    } else if(open_mode == FSOM_CREATE_NEW) {
        if(access(resolved, F_OK) == 0) {
            file->last_error = FSE_EXIST;
            return false;
        }
        mode = read_requested ? "w+b" : "wb";
    } else if(open_mode == FSOM_OPEN_APPEND) {
        mode = read_requested ? "a+b" : "ab";
    } else if(open_mode == FSOM_OPEN_ALWAYS) {
        if(access(resolved, F_OK) == 0) {
            mode = write_requested ? (read_requested ? "r+b" : "wb") : "rb";
        } else {
            mode = read_requested ? "w+b" : "wb";
        }
    } else {
        mode = write_requested ? (read_requested ? "r+b" : "wb") : "rb";
    }

    file->fp = fopen(resolved, mode);
    if(!file->fp) {
        file->last_error = (errno == ENOENT) ? FSE_NOT_EXIST : FSE_DENIED;
        return false;
    }

    file->is_open = true;
    file->last_error = FSE_OK;
    return true;
}

bool storage_file_close(File* file) {
    if(!file) return false;
    if(file->fp) {
        fclose(file->fp);
        file->fp = NULL;
    }
    file->is_open = false;
    file->last_error = FSE_OK;
    return true;
}

bool storage_file_is_open(File* file) {
    return file && file->is_open;
}

bool storage_file_is_dir(File* file) {
    (void)file;
    return false;
}

size_t storage_file_read(File* file, void* buff, size_t bytes_to_read) {
    if(!file || !file->is_open || !file->fp || !buff) return 0;
    return fread(buff, 1, bytes_to_read, file->fp);
}

size_t storage_file_write(File* file, const void* buff, size_t bytes_to_write) {
    if(!file || !file->is_open || !file->fp || !buff) return 0;
    return fwrite(buff, 1, bytes_to_write, file->fp);
}

bool storage_file_seek(File* file, uint32_t offset, bool from_start) {
    if(!file || !file->is_open || !file->fp) return false;
    return fseek(file->fp, (long)offset, from_start ? SEEK_SET : SEEK_CUR) == 0;
}

uint64_t storage_file_tell(File* file) {
    if(!file || !file->is_open || !file->fp) return 0;
    long pos = ftell(file->fp);
    return pos >= 0 ? (uint64_t)pos : 0;
}

bool storage_file_truncate(File* file) {
    if(!file || !file->is_open || !file->fp) return false;
    long pos = ftell(file->fp);
    if(pos < 0) return false;
    fflush(file->fp);
    return ftruncate(fileno(file->fp), pos) == 0;
}

uint64_t storage_file_size(File* file) {
    if(!file || !file->is_open || !file->fp) return 0;
    long cur = ftell(file->fp);
    fseek(file->fp, 0, SEEK_END);
    long end = ftell(file->fp);
    if(cur >= 0) {
        fseek(file->fp, cur, SEEK_SET);
    }
    return end >= 0 ? (uint64_t)end : 0;
}

bool storage_file_eof(File* file) {
    if(!file || !file->is_open || !file->fp) return true;
    return storage_file_tell(file) >= storage_file_size(file);
}

FS_Error storage_file_get_error(File* file) {
    return file ? file->last_error : FSE_INVALID_PARAMETER;
}

bool storage_common_remove(Storage* storage, const char* path) {
    (void)storage;
    if(!path) return false;
    char resolved[1024];
    resolve_storage_path(path, resolved, sizeof(resolved));
    return unlink(resolved) == 0;
}

void storage_get_next_filename(
    Storage* storage,
    const char* dirname,
    const char* filename,
    const char* fileextension,
    FuriString* nextfilename,
    uint8_t max_len) {
    (void)storage;
    (void)max_len;
    for(uint32_t i = 0; i < 1000; ++i) {
        if(i == 0) {
            furi_string_set_str(nextfilename, filename);
        } else {
            furi_string_printf(nextfilename, "%s_%lu", filename, (unsigned long)i);
        }
        char probe[1024];
        char resolved_dir[512];
        resolve_storage_path(dirname, resolved_dir, sizeof(resolved_dir));
        snprintf(
            probe,
            sizeof(probe),
            "%s/%s%s",
            resolved_dir,
            furi_string_get_cstr(nextfilename),
            fileextension ? fileextension : "");
        if(access(probe, F_OK) != 0) {
            return;
        }
    }
}

/* POSIX file/log shims required by Flipper's mJS engine. */
char* cs_read_file(const char* path, size_t* size) {
    char resolved[1024];
    resolve_storage_path(path, resolved, sizeof(resolved));
    FILE* fp = fopen(resolved, "rb");
    if(!fp) return NULL;
    fseek(fp, 0, SEEK_END);
    long len = ftell(fp);
    if(len < 0) {
        fclose(fp);
        return NULL;
    }
    fseek(fp, 0, SEEK_SET);
    char* buf = (char*)malloc((size_t)len + 1);
    if(!buf) {
        fclose(fp);
        return NULL;
    }
    size_t read_len = fread(buf, 1, (size_t)len, fp);
    fclose(fp);
    buf[read_len] = '\0';
    if(size) *size = read_len;
    return buf;
}

char* json_fread(const char* path) {
    size_t sz = 0;
    return cs_read_file(path, &sz);
}

int json_vfprintf(const char* file_name, const char* fmt, va_list ap) {
    (void)file_name;
    (void)fmt;
    (void)ap;
    return 0;
}

int json_prettify_file(const char* file_name) {
    (void)file_name;
    return 0;
}

struct json_out;
int json_printer_file(struct json_out* out, const char* buf, size_t len) {
    (void)out;
    (void)buf;
    (void)len;
    return 0;
}

int cs_log_print_prefix(int level, const char* file, int ln) {
    (void)level;
    (void)file;
    (void)ln;
    return 0;
}

void cs_log_printf(const char* fmt, ...) {
    va_list args;
    va_start(args, fmt);
    __android_log_vprint(ANDROID_LOG_DEBUG, "DeaphFlipperJS", fmt, args);
    va_end(args);
}

/* Android IR transmission hooks (physical TX handled in Kotlin ConsumerIrManager or USB-C OTG). */
void infrared_send(const InfraredMessage* message, int times) {
    if(!message) return;
    __android_log_print(
        ANDROID_LOG_INFO,
        ANDROID_SHIM_TAG,
        "IR TX request (protocol=%d addr=0x%X cmd=0x%X times=%d)",
        (int)message->protocol,
        message->address,
        message->command,
        times);
}

void infrared_send_raw(const uint32_t timings[], uint32_t timings_cnt, bool start_from_mark) {
    (void)timings;
    (void)start_from_mark;
    __android_log_print(
        ANDROID_LOG_INFO,
        ANDROID_SHIM_TAG,
        "IR RAW TX request (%u timings)",
        timings_cnt);
}

void infrared_send_raw_ext(
    const uint32_t timings[],
    uint32_t timings_cnt,
    bool start_from_mark,
    uint32_t frequency,
    float duty_cycle) {
    (void)timings;
    (void)start_from_mark;
    __android_log_print(
        ANDROID_LOG_INFO,
        ANDROID_SHIM_TAG,
        "IR RAW EXT TX (%u timings, %u Hz, duty %.2f)",
        timings_cnt,
        frequency,
        (double)duty_cycle);
}
