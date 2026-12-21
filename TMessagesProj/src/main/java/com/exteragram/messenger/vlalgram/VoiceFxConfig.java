package com.exteragram.messenger.vlalgram;

/** Настройки голосовых эффектов: пресеты и ручные параметры. */
public final class VoiceFxConfig {
    private VoiceFxConfig() {}

    public static final int EFFECT_NONE = 0;
    public static final int EFFECT_ROBOT = 1;
    public static final int EFFECT_CHIPMUNK = 2;
    public static final int EFFECT_DEMON = 3;
    public static final int EFFECT_ECHO = 4;
    public static final int EFFECT_HIGH = 5;
    public static final int EFFECT_LOW = 6;
    public static final int EFFECT_CUSTOM = 7;
    public static final int EFFECT_COUNT = 8;

    public static int getEffect() {
        return SignatureConfig.prefs().getInt("voice_fx_effect", EFFECT_NONE);
    }
    public static void setEffect(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_effect", Math.max(0, Math.min(EFFECT_COUNT - 1, value))).apply();
    }
    public static int getPitch() {
        return SignatureConfig.prefs().getInt("voice_fx_pitch", 0);
    }
    public static void setPitch(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_pitch", Math.max(-12, Math.min(12, value))).apply();
    }
    public static int getFormant() {
        return SignatureConfig.prefs().getInt("voice_fx_formant", 0);
    }
    public static void setFormant(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_formant", Math.max(-50, Math.min(50, value))).apply();
    }
    public static int getEchoMix() {
        return SignatureConfig.prefs().getInt("voice_fx_echo_mix", 30);
    }
    public static void setEchoMix(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_echo_mix", Math.max(0, Math.min(80, value))).apply();
    }
    public static int getEchoDelay() {
        return SignatureConfig.prefs().getInt("voice_fx_echo_delay", 180);
    }
    public static void setEchoDelay(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_echo_delay", Math.max(40, Math.min(400, value))).apply();
    }
    public static int getDistortion() {
        return SignatureConfig.prefs().getInt("voice_fx_distortion", 40);
    }
    public static void setDistortion(int value) {
        SignatureConfig.prefs().edit().putInt("voice_fx_distortion", Math.max(0, Math.min(100, value))).apply();
    }

    public static boolean isEffectEnabled() {
        return getEffect() != EFFECT_NONE;
    }

    public static void applyPresetDefaults(int effect) {
        switch (effect) {
            case EFFECT_ROBOT:
                setPitch(0); setFormant(0); setEchoMix(10); setEchoDelay(90); setDistortion(55);
                break;
            case EFFECT_CHIPMUNK:
                setPitch(7); setFormant(30); setEchoMix(0); setEchoDelay(160); setDistortion(0);
                break;
            case EFFECT_DEMON:
                setPitch(-7); setFormant(-30); setEchoMix(25); setEchoDelay(220); setDistortion(35);
                break;
            case EFFECT_ECHO:
                setPitch(0); setFormant(0); setEchoMix(45); setEchoDelay(220); setDistortion(0);
                break;
            case EFFECT_HIGH:
                setPitch(4); setFormant(12); setEchoMix(0); setEchoDelay(160); setDistortion(0);
                break;
            case EFFECT_LOW:
                setPitch(-4); setFormant(-12); setEchoMix(0); setEchoDelay(160); setDistortion(0);
                break;
            default:
                setPitch(0); setFormant(0); setEchoMix(0); setEchoDelay(180); setDistortion(0);
        }
    }
}
