package com.exteragram.messenger.vlalgram.voice

import com.exteragram.messenger.vlalgram.VoiceFxConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Потоковый голосовой эффект для PCM16: сдвиг тона (двухоконный гранулятор),
 * тембр, дисторшн и эхо. Обрабатывает кадр на месте.
 */
class VoiceFxProcessor(private val sampleRate: Int) {

    private val ring = ShortArray(RING_SIZE)
    private val delayLine = ShortArray(sampleRate * MAX_DELAY_MS / 1000 + 1)
    private var frameIn = ShortArray(960)
    private var frameOut = ShortArray(960)

    private var writeCount = 0L
    private var outputClock = 0L
    private var delayIndex = 0
    private var lowPass = 0f

    private var step = 1.0
    private var pitchActive = false
    private var formant = 0f
    private var echoMix = 0f
    private var echoDelaySamples = 1
    private var distortion = 0f

    fun configure(
        effect: Int,
        manualPitch: Int,
        manualFormant: Int,
        manualEchoMix: Int,
        manualEchoDelay: Int,
        manualDistortion: Int,
    ) {
        val params = when (effect) {
            VoiceFxConfig.EFFECT_ROBOT -> intArrayOf(0, 0, 10, 90, 55)
            VoiceFxConfig.EFFECT_CHIPMUNK -> intArrayOf(7, 30, 0, 160, 0)
            VoiceFxConfig.EFFECT_DEMON -> intArrayOf(-7, -30, 25, 220, 35)
            VoiceFxConfig.EFFECT_ECHO -> intArrayOf(0, 0, 45, 220, 0)
            VoiceFxConfig.EFFECT_HIGH -> intArrayOf(4, 12, 0, 160, 0)
            VoiceFxConfig.EFFECT_LOW -> intArrayOf(-4, -12, 0, 160, 0)
            VoiceFxConfig.EFFECT_CUSTOM -> intArrayOf(
                manualPitch, manualFormant, manualEchoMix, manualEchoDelay, manualDistortion
            )
            else -> intArrayOf(0, 0, 0, 180, 0)
        }
        val semitones = params[0].coerceIn(-12, 12)
        step = 2.0.pow(semitones / 12.0)
        pitchActive = semitones != 0
        formant = params[1].coerceIn(-50, 50) / 100f
        echoMix = params[2].coerceIn(0, 80) / 100f
        echoDelaySamples = (params[3].coerceIn(40, 400) * sampleRate / 1000)
            .coerceIn(1, delayLine.size - 1)
        distortion = params[4].coerceIn(0, 100) / 100f
    }

    fun process(buffer: ByteBuffer, byteCount: Int) {
        val count = byteCount / 2
        if (count <= 0) {
            return
        }
        if (frameIn.size < count) {
            frameIn = ShortArray(count)
            frameOut = ShortArray(count)
        }
        val view = buffer.duplicate().order(ByteOrder.nativeOrder())
        view.position(0)
        view.limit(byteCount)
        for (i in 0 until count) {
            frameIn[i] = view.getShort()
        }
        for (i in 0 until count) {
            frameOut[i] = processSample(frameIn[i])
        }
        view.position(0)
        for (i in 0 until count) {
            view.putShort(frameOut[i])
        }
        buffer.position(0)
        buffer.limit(byteCount)
    }

    private fun processSample(sample: Short): Short {
        ring[(writeCount % RING_SIZE).toInt()] = sample
        writeCount++
        var value = if (pitchActive) readPitchShifted() else sample.toFloat()
        if (formant != 0f) {
            value = applyFormant(value)
        }
        if (distortion > 0f) {
            value = applyDistortion(value)
        }
        if (echoMix > 0f) {
            value = applyEcho(value)
        }
        return clampShort(value)
    }

    private fun readPitchShifted(): Float {
        val phase = positiveModulo((step - 1.0) * outputClock.toDouble(), PITCH_WINDOW)
        val phase1 = (phase + PITCH_WINDOW / 2.0) % PITCH_WINDOW
        val gain0 = (1.0 - abs(phase - PITCH_WINDOW / 2.0) / (PITCH_WINDOW / 2.0)).toFloat()
        val gain1 = 1f - gain0
        val first = readRingInterpolated(-PITCH_WINDOW + phase)
        val second = readRingInterpolated(-PITCH_WINDOW + phase1)
        outputClock++
        return first * gain0 + second * gain1
    }

    private fun positiveModulo(value: Double, modulus: Double): Double {
        val result = value % modulus
        return if (result < 0) result + modulus else result
    }

    private fun readRingInterpolated(offset: Double): Float {
        val position = (writeCount - 1).toDouble() + offset
        if (position < 0) {
            return 0f
        }
        val base = floor(position).toLong()
        val fraction = (position - base).toFloat()
        val a = ringAt(base)
        val b = ringAt(base + 1)
        return a + (b - a) * fraction
    }

    private fun ringAt(index: Long): Float {
        if (index < 0) {
            return 0f
        }
        return ring[(index % RING_SIZE).toInt()].toFloat()
    }

    private fun applyFormant(value: Float): Float {
        lowPass += 0.12f * (value - lowPass)
        return if (formant > 0f) {
            value + (value - lowPass) * formant * 1.6f
        } else {
            value + (lowPass - value) * (-formant) * 0.9f
        }
    }

    private fun applyDistortion(value: Float): Float {
        val drive = 1f + distortion * 8f
        val normalized = value / 32768f
        val shaped = tanh(normalized * drive) / tanh(drive)
        return shaped * 32768f
    }

    private fun applyEcho(value: Float): Float {
        delayIndex = (delayIndex + 1) % delayLine.size
        val readIndex = (delayIndex - echoDelaySamples + delayLine.size) % delayLine.size
        val delayed = delayLine[readIndex].toFloat()
        val feedback = value + delayed * echoMix * 0.35f
        delayLine[delayIndex] = clampShort(feedback)
        return value + delayed * echoMix
    }

    private fun clampShort(value: Float): Short {
        return when {
            value > 32767f -> Short.MAX_VALUE
            value < -32768f -> Short.MIN_VALUE
            else -> value.toInt().toShort()
        }
    }

    private companion object {
        const val RING_SIZE = 8192
        const val PITCH_WINDOW = 2048.0
        const val MAX_DELAY_MS = 400
    }
}
