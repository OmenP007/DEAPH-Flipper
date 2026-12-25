#pragma once

/**
 * Android AArch64 / x86_64 replacement for Flipper Zero's ARMv7-M check.h.
 * Routes crash/assert macros to Android logcat and abort() without STM32 r12/bkpt asm.
 */

#include <m-core.h>
#include "common_defines.h"

#ifdef __cplusplus
extern "C" {
#endif

#define __FURI_ASSERT_MESSAGE_FLAG ((const char*)0x01)
#define __FURI_CHECK_MESSAGE_FLAG  ((const char*)0x02)

FURI_NORETURN void __furi_crash_implementation(const char* message);
FURI_NORETURN void __furi_halt_implementation(const char* message);

#define __furi_crash(message) \
    do { \
        __furi_crash_implementation((const char*)(message)); \
    } while(0)

#define furi_crash(...) M_APPLY(__furi_crash, M_IF_EMPTY(__VA_ARGS__)((NULL), (__VA_ARGS__)))

#define __furi_halt(message) \
    do { \
        __furi_halt_implementation((const char*)(message)); \
    } while(0)

#define furi_halt(...) M_APPLY(__furi_halt, M_IF_EMPTY(__VA_ARGS__)((NULL), (__VA_ARGS__)))

#define __furi_check(__e, __m) \
    do { \
        if(!(__e)) { \
            __furi_crash(__m); \
        } \
    } while(0)

#define furi_check(...) \
    M_APPLY(__furi_check, M_DEFAULT_ARGS(2, (__FURI_CHECK_MESSAGE_FLAG), __VA_ARGS__))

#ifdef FURI_DEBUG
#define __furi_assert(__e, __m) \
    do { \
        if(!(__e)) { \
            __furi_crash(__m); \
        } \
    } while(0)
#else
#define __furi_assert(__e, __m) \
    do { \
        ((void)(__e)); \
        ((void)(__m)); \
    } while(0)
#endif

#define furi_assert(...) \
    M_APPLY(__furi_assert, M_DEFAULT_ARGS(2, (__FURI_ASSERT_MESSAGE_FLAG), __VA_ARGS__))

#define furi_break(__e) \
    do { \
        if(!(__e)) { \
            __furi_crash("furi_break"); \
        } \
    } while(0)

#ifdef __cplusplus
}
#endif
