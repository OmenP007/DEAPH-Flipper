#pragma once

/**
 * Android POSIX storage shim for Flipper Zero's Storage API.
 * Also pulls core check/string/log headers to mirror fbt pre-includes for toolbox files.
 */

#include <stdint.h>
#include <stdbool.h>
#include <stddef.h>

#include <core/common_defines.h>
#include <core/check.h>
#include <core/log.h>
#include <core/string.h>
#include <storage/filesystem_api_defines.h>

#ifdef __cplusplus
extern "C" {
#endif

#define STORAGE_INT_PATH_PREFIX        "/int"
#define STORAGE_EXT_PATH_PREFIX        "/ext"
#define STORAGE_ANY_PATH_PREFIX        "/any"
#define STORAGE_APP_DATA_PATH_PREFIX   "/data"
#define STORAGE_APP_ASSETS_PATH_PREFIX "/assets"

#define INT_PATH(path)        STORAGE_INT_PATH_PREFIX "/" path
#define EXT_PATH(path)        STORAGE_EXT_PATH_PREFIX "/" path
#define ANY_PATH(path)        STORAGE_ANY_PATH_PREFIX "/" path
#define APP_DATA_PATH(path)   STORAGE_APP_DATA_PATH_PREFIX "/" path
#define APP_ASSETS_PATH(path) STORAGE_APP_ASSETS_PATH_PREFIX "/" path

#define RECORD_STORAGE "storage"

typedef struct Storage Storage;

Storage* storage_android_get_instance(void);

static inline void* furi_record_open(const char* name) {
    (void)name;
    return storage_android_get_instance();
}

static inline void furi_record_close(const char* name) {
    (void)name;
}

File* storage_file_alloc(Storage* storage);
void storage_file_free(File* file);

bool storage_file_open(
    File* file,
    const char* path,
    FS_AccessMode access_mode,
    FS_OpenMode open_mode);

bool storage_file_close(File* file);
bool storage_file_is_open(File* file);
bool storage_file_is_dir(File* file);
size_t storage_file_read(File* file, void* buff, size_t bytes_to_read);
size_t storage_file_write(File* file, const void* buff, size_t bytes_to_write);
bool storage_file_seek(File* file, uint32_t offset, bool from_start);
uint64_t storage_file_tell(File* file);
bool storage_file_truncate(File* file);
uint64_t storage_file_size(File* file);
bool storage_file_eof(File* file);
FS_Error storage_file_get_error(File* file);
bool storage_common_remove(Storage* storage, const char* path);

void storage_get_next_filename(
    Storage* storage,
    const char* dirname,
    const char* filename,
    const char* fileextension,
    FuriString* nextfilename,
    uint8_t max_len);

#ifdef __cplusplus
}
#endif
