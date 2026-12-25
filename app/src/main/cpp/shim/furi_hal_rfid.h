#pragma once

#include <stdint.h>
#include <stdbool.h>

#ifdef __cplusplus
extern "C" {
#endif

static inline void furi_delay_us(uint32_t microseconds) {
    (void)microseconds;
}

static inline void furi_hal_rfid_tim_read_start(float freq, float duty_cycle) {
    (void)freq;
    (void)duty_cycle;
}

static inline void furi_hal_rfid_tim_read_stop(void) {
}

static inline void furi_hal_rfid_tim_read_pause(void) {
}

static inline void furi_hal_rfid_tim_read_continue(void) {
}

static inline void furi_hal_rfid_pin_pull_release(void) {
}

static inline void furi_hal_rfid_pins_reset(void) {
}

#ifdef __cplusplus
}
#endif
