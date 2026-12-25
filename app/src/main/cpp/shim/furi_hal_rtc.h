#pragma once

#include <stdint.h>
#include <stdbool.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef enum {
    FuriHalRtcLocaleUnitsMetric = 0,
    FuriHalRtcLocaleUnitsImperial = 1,
} FuriHalRtcLocaleUnits;

static inline FuriHalRtcLocaleUnits furi_hal_rtc_get_locale_units(void) {
    return FuriHalRtcLocaleUnitsMetric;
}

#ifdef __cplusplus
}
#endif
