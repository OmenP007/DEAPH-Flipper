#pragma once

#ifndef _ATTRIBUTE
#define _ATTRIBUTE(attrs) __attribute__(attrs)
#endif

#ifndef __cplusplus
/* Android Bionic omits non-standard newlib itoa() used by Flipper's mJS Number.prototype.toString(). */
static inline char* itoa(int value, char* str, int base) {
    if(!str || base < 2 || base > 36) return str;
    static const char digits[] = "0123456789abcdefghijklmnopqrstuvwxyz";
    char buf[36];
    int i = 0;
    unsigned int uval;
    int neg = 0;
    if(value < 0 && base == 10) {
        neg = 1;
        uval = (unsigned int)(-(value + 1)) + 1u;
    } else {
        uval = (unsigned int)value;
    }
    do {
        buf[i++] = digits[uval % (unsigned int)base];
        uval /= (unsigned int)base;
    } while(uval != 0);
    if(neg) buf[i++] = '-';
    int j = 0;
    while(i > 0) {
        str[j++] = buf[--i];
    }
    str[j] = '\0';
    return str;
}
#endif
