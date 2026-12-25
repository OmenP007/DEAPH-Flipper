#pragma once

#include <core/common_defines.h>
#include <furi_hal_gpio.h>
#include <furi_hal_infrared.h>

#ifdef __cplusplus
extern "C" {
#endif

void furi_android_set_storage_root(const char* root_path);
const char* furi_android_get_storage_root(void);

#ifdef __cplusplus
}
#endif
