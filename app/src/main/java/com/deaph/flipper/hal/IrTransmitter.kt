package com.deaph.flipper.hal

import android.content.Context
import android.hardware.ConsumerIrManager

class IrTransmitter(context: Context) {

    private val manager = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    fun hasBuiltInIr(): Boolean = manager?.hasIrEmitter() == true

    fun transmitNative(frequencyHz: Int, patternMicros: IntArray): Boolean {
        val ir = manager ?: return false
        if (!ir.hasIrEmitter() || patternMicros.isEmpty()) return false
        return runCatching {
            ir.transmit(frequencyHz, patternMicros)
            true
        }.getOrDefault(false)
    }
}
