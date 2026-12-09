package com.phonekey.core.hid

/** Input report bodies for [ReportDescriptor.MOUSE_ID] (without the report ID byte). */
object MouseReport {
    const val LEFT = 0x01
    const val RIGHT = 0x02
    const val MIDDLE = 0x04

    const val SIZE = 5

    /** Largest movement one report can carry; larger moves take several reports. */
    const val MAX_DELTA = 127

    /** Every value is clamped to ±[MAX_DELTA], as the descriptor declares. */
    fun of(buttons: Int, dx: Int = 0, dy: Int = 0, wheel: Int = 0, pan: Int = 0): ByteArray = byteArrayOf(
        buttons.toByte(),
        dx.clamp(),
        dy.clamp(),
        wheel.clamp(),
        pan.clamp(),
    )

    private fun Int.clamp(): Byte = coerceIn(-MAX_DELTA, MAX_DELTA).toByte()
}

