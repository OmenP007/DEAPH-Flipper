cmake_minimum_required(VERSION 3.22.1)
project(flipper_core LANGUAGES C CXX)

set(FLIPPER_FW_DIR "${CMAKE_CURRENT_LIST_DIR}/../../../../../flipperzero-firmware")
if(NOT EXISTS "${FLIPPER_FW_DIR}/lib/flipper_format/flipper_format.c")
    message(FATAL_ERROR "flipperzero-firmware introuvable dans ${FLIPPER_FW_DIR}")
endif()
if(NOT EXISTS "${FLIPPER_FW_DIR}/lib/mlib/m-core.h")
    message(FATAL_ERROR "Sous-module lib/mlib manquant dans ${FLIPPER_FW_DIR}/lib/mlib")
endif()

set(FLIPPER_C_SOURCES
    "${CMAKE_CURRENT_LIST_DIR}/shim/android_furi_shim.c"
    "${FLIPPER_FW_DIR}/furi/core/string.c"
    "${FLIPPER_FW_DIR}/lib/bit_lib/bit_lib.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/hex.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/strint.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/float_tools.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/crc32_calc.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/varint.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/bit_buffer.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/manchester_decoder.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/manchester_encoder.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/protocols/protocol_dict.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/stream/stream.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/stream/stream_cache.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/stream/string_stream.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/stream/file_stream.c"
    "${FLIPPER_FW_DIR}/lib/toolbox/stream/buffered_file_stream.c"
    "${FLIPPER_FW_DIR}/lib/flipper_format/flipper_format.c"
    "${FLIPPER_FW_DIR}/lib/flipper_format/flipper_format_stream.c"
    # Infrared codecs
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/infrared.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/common/infrared_common_decoder.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/common/infrared_common_encoder.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/nec/infrared_decoder_nec.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/nec/infrared_encoder_nec.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/nec/infrared_protocol_nec.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/samsung/infrared_decoder_samsung.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/samsung/infrared_encoder_samsung.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/samsung/infrared_protocol_samsung.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc5/infrared_decoder_rc5.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc5/infrared_encoder_rc5.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc5/infrared_protocol_rc5.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc6/infrared_decoder_rc6.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc6/infrared_encoder_rc6.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rc6/infrared_protocol_rc6.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/sirc/infrared_decoder_sirc.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/sirc/infrared_encoder_sirc.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/sirc/infrared_protocol_sirc.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/kaseikyo/infrared_decoder_kaseikyo.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/kaseikyo/infrared_encoder_kaseikyo.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/kaseikyo/infrared_protocol_kaseikyo.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rca/infrared_decoder_rca.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rca/infrared_encoder_rca.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/rca/infrared_protocol_rca.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/pioneer/infrared_decoder_pioneer.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/pioneer/infrared_encoder_pioneer.c"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder/pioneer/infrared_protocol_pioneer.c"
    "${FLIPPER_FW_DIR}/lib/infrared/signal/infrared_signal.c"
    # LF RFID 125 kHz protocols (27 formats)
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/em4305.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/fsk_demod.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/fsk_ocs.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/iso_3166.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/t5577.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/tools/varint_pair.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/lfrfid_protocols.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_avid.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_awid.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_electra.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_em4100.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_fdx_a.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_fdx_b.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_gallagher.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_gproxii.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_h10301.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_hid_ex_generic.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_hid_generic.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_idteck.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_indala224.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_indala26.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_io_prox_xsf.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_jablotron.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_keri.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_nexwatch.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_noralsy.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_pac_stanley.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_paradox.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_pyramid.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_securakey.c"
    "${FLIPPER_FW_DIR}/lib/lfrfid/protocols/protocol_viking.c"
    # mJS JavaScript engine
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_array.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_array_buf.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_bcode.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_builtin.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_core.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_dataview.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_exec.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_ffi.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_gc.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_json.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_object.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_parser.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_primitive.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_string.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_tok.c"
    "${FLIPPER_FW_DIR}/lib/mjs/mjs_util.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/cs_dbg.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/cs_dirent.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/cs_file.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/cs_time.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/cs_varint.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/mbuf.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/mg_str.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/str_util.c"
    "${FLIPPER_FW_DIR}/lib/mjs/common/frozen/frozen.c"
    "${FLIPPER_FW_DIR}/lib/mjs/ffi/ffi.c"
)

add_library(flipper_core SHARED
    ${FLIPPER_C_SOURCES}
    "${CMAKE_CURRENT_LIST_DIR}/flipper_core_jni.cpp"
)

# Order matters: local Android shim headers shadow STM32/FreeRTOS firmware headers.
target_include_directories(flipper_core PRIVATE
    "${CMAKE_CURRENT_LIST_DIR}/shim"
    "${FLIPPER_FW_DIR}"
    "${FLIPPER_FW_DIR}/furi"
    "${FLIPPER_FW_DIR}/lib"
    "${FLIPPER_FW_DIR}/lib/mlib"
    "${FLIPPER_FW_DIR}/lib/toolbox"
    "${FLIPPER_FW_DIR}/lib/flipper_format"
    "${FLIPPER_FW_DIR}/lib/infrared/encoder_decoder"
    "${FLIPPER_FW_DIR}/lib/infrared/signal"
    "${FLIPPER_FW_DIR}/lib/infrared/worker"
    "${FLIPPER_FW_DIR}/lib/lfrfid"
    "${FLIPPER_FW_DIR}/lib/mjs"
    "${FLIPPER_FW_DIR}/targets/furi_hal_include"
    "${FLIPPER_FW_DIR}/applications/services"
)

target_compile_options(flipper_core PRIVATE
    "-include" "${CMAKE_CURRENT_LIST_DIR}/shim/android_preinclude.h"
)

set_source_files_properties(${FLIPPER_C_SOURCES} PROPERTIES
    COMPILE_OPTIONS "-Wno-unused-parameter;-Wno-sign-compare;-Wno-gnu-statement-expression;-Wno-incompatible-pointer-types;-Wno-redundant-decls;-Wno-unused-function;-Wno-format;-Wno-implicit-fallthrough;-Wno-missing-field-initializers"
)

find_library(log-lib log)
target_link_libraries(flipper_core ${log-lib} m)
