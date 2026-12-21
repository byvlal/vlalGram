package com.exteragram.messenger.vlalgram

import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Голосовые эффекты: пресеты и ручная настройка. */
class VoiceFxPreferencesActivity : BasePreferencesActivity() {

    private enum class VoiceItem {
        EFFECT,
        PITCH,
        FORMANT,
        ECHO_MIX,
        ECHO_DELAY,
        DISTORTION
    }

    override fun getTitle(): String = getString(R.string.VlalVoiceTitle)

    private fun effectLabel(effect: Int): String = when (effect) {
        VoiceFxConfig.EFFECT_ROBOT -> getString(R.string.VlalVoiceRobot)
        VoiceFxConfig.EFFECT_CHIPMUNK -> getString(R.string.VlalVoiceChipmunk)
        VoiceFxConfig.EFFECT_DEMON -> getString(R.string.VlalVoiceDemon)
        VoiceFxConfig.EFFECT_ECHO -> getString(R.string.VlalVoiceEcho)
        VoiceFxConfig.EFFECT_HIGH -> getString(R.string.VlalVoiceHigh)
        VoiceFxConfig.EFFECT_LOW -> getString(R.string.VlalVoiceLow)
        VoiceFxConfig.EFFECT_CUSTOM -> getString(R.string.VlalVoiceCustom)
        else -> getString(R.string.VlalVoiceNone)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uButton(
                VoiceItem.EFFECT,
                getString(R.string.VlalVoiceEffect),
                R.drawable.msg_media,
                value = effectLabel(VoiceFxConfig.getEffect()),
                subtext = getString(R.string.VlalVoiceEffectInfo),
            )
        )
        items.add(
            uButton(
                VoiceItem.PITCH,
                getString(R.string.VlalVoicePitch),
                value = LocaleController.formatString(R.string.VlalVoiceValueInt, VoiceFxConfig.getPitch()),
                subtext = getString(R.string.VlalVoicePitchInfo),
            )
        )
        items.add(
            uButton(
                VoiceItem.FORMANT,
                getString(R.string.VlalVoiceFormant),
                value = LocaleController.formatString(R.string.VlalVoiceValuePercent, VoiceFxConfig.getFormant()),
                subtext = getString(R.string.VlalVoiceFormantInfo),
            )
        )
        items.add(
            uButton(
                VoiceItem.ECHO_MIX,
                getString(R.string.VlalVoiceEchoMix),
                value = LocaleController.formatString(R.string.VlalVoiceValuePercent, VoiceFxConfig.getEchoMix()),
                subtext = getString(R.string.VlalVoiceEchoMixInfo),
            )
        )
        items.add(
            uButton(
                VoiceItem.ECHO_DELAY,
                getString(R.string.VlalVoiceEchoDelay),
                value = LocaleController.formatString(R.string.VlalVoiceValueMs, VoiceFxConfig.getEchoDelay()),
                subtext = getString(R.string.VlalVoiceEchoDelayInfo),
            )
        )
        items.add(
            uButton(
                VoiceItem.DISTORTION,
                getString(R.string.VlalVoiceDistortion),
                value = LocaleController.formatString(R.string.VlalVoiceValuePercent, VoiceFxConfig.getDistortion()),
                subtext = getString(R.string.VlalVoiceDistortionInfo),
                showDivider = false,
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalVoiceCustomInfo) + " " + getString(R.string.VlalVoiceInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            VoiceItem.EFFECT.ordinal + 1 -> {
                val options = Array(VoiceFxConfig.EFFECT_COUNT) { effectLabel(it) }
                showListDialog(
                    item,
                    options,
                    getString(R.string.VlalVoiceEffect),
                    VoiceFxConfig.getEffect(),
                ) { index ->
                    VoiceFxConfig.setEffect(index)
                    if (index != VoiceFxConfig.EFFECT_CUSTOM) {
                        VoiceFxConfig.applyPresetDefaults(index)
                    }
                    listView.adapter?.update(true)
                }
            }
            VoiceItem.PITCH.ordinal + 1 -> showSlider(
                item, getString(R.string.VlalVoicePitch), -12, 12, VoiceFxConfig.getPitch(), "int"
            ) { VoiceFxConfig.setPitch(it) }
            VoiceItem.FORMANT.ordinal + 1 -> showSlider(
                item, getString(R.string.VlalVoiceFormant), -50, 50, VoiceFxConfig.getFormant(), "percent"
            ) { VoiceFxConfig.setFormant(it) }
            VoiceItem.ECHO_MIX.ordinal + 1 -> showSlider(
                item, getString(R.string.VlalVoiceEchoMix), 0, 80, VoiceFxConfig.getEchoMix(), "percent"
            ) { VoiceFxConfig.setEchoMix(it) }
            VoiceItem.ECHO_DELAY.ordinal + 1 -> showSlider(
                item, getString(R.string.VlalVoiceEchoDelay), 40, 400, VoiceFxConfig.getEchoDelay(), "ms"
            ) { VoiceFxConfig.setEchoDelay(it) }
            VoiceItem.DISTORTION.ordinal + 1 -> showSlider(
                item, getString(R.string.VlalVoiceDistortion), 0, 100, VoiceFxConfig.getDistortion(), "percent"
            ) { VoiceFxConfig.setDistortion(it) }
        }
    }

    private fun formatValue(kind: String, value: Int): String = when (kind) {
        "percent" -> LocaleController.formatString(R.string.VlalVoiceValuePercent, value)
        "ms" -> LocaleController.formatString(R.string.VlalVoiceValueMs, value)
        else -> LocaleController.formatString(R.string.VlalVoiceValueInt, value)
    }

    private fun showSlider(
        item: UItem,
        title: String,
        min: Int,
        max: Int,
        current: Int,
        kind: String,
        onSet: (Int) -> Unit,
    ) {
        val activityContext = context ?: return
        val label = TextView(activityContext)
        label.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider))
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16f)
        label.text = formatValue(kind, current)
        val seekBar = SeekBar(activityContext)
        seekBar.max = max - min
        seekBar.progress = (current - min).coerceIn(0, max - min)
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                label.text = formatValue(kind, progress + min)
            }
            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })
        val container = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(24f), AndroidUtilities.dp(8f), AndroidUtilities.dp(24f), AndroidUtilities.dp(8f))
            addView(label, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
            addView(seekBar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 8f, 0f, 0f))
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(title)
            .setView(container)
            .setPositiveButton(getString(R.string.Done)) { dialog, _ ->
                onSet((seekBar.progress + min).coerceIn(min, max))
                dialog.dismiss()
                listView.adapter?.update(true)
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }
}
