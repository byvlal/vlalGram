package com.exteragram.messenger.vlalgram

import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Чистые скриншоты: авто-предложение экспорта, маски и стиль в режиме презентации. */
class CleanShotPreferencesActivity : BasePreferencesActivity() {

    private enum class CleanItem {
        AUTO,
        MASK_HEADER,
        MASK_INPUT,
        MASK_KEYBOARD,
        FRAME,
        MASK_STYLE,
        PRES_MODE
    }

    override fun getTitle(): String = getString(R.string.VlalCleanShotsTitle)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            uCheck(
                CleanItem.AUTO,
                getString(R.string.VlalCleanAuto),
                CleanShotConfig.isAutoClean(),
                subtext = getString(R.string.VlalCleanAutoInfo),
            )
        )
        items.add(
            uCheck(
                CleanItem.MASK_HEADER,
                getString(R.string.VlalCleanMaskHeader),
                CleanShotConfig.isMaskHeader(),
                subtext = getString(R.string.VlalCleanMaskHeaderInfo),
            )
        )
        items.add(
            uCheck(
                CleanItem.MASK_INPUT,
                getString(R.string.VlalCleanMaskInput),
                CleanShotConfig.isMaskInput(),
                subtext = getString(R.string.VlalCleanMaskInputInfo),
            )
        )
        items.add(
            uCheck(
                CleanItem.MASK_KEYBOARD,
                getString(R.string.VlalCleanMaskKeyboard),
                CleanShotConfig.isMaskKeyboard(),
                subtext = getString(R.string.VlalCleanMaskKeyboardInfo),
            )
        )
        items.add(
            uCheck(
                CleanItem.FRAME,
                getString(R.string.VlalCleanFrame),
                CleanShotConfig.isFrame(),
                subtext = getString(R.string.VlalCleanFrameInfo),
            )
        )
        items.add(
            uButton(
                CleanItem.MASK_STYLE,
                getString(R.string.VlalCleanMaskStyle),
                value = maskStyleLabel(CleanShotConfig.getMaskStyle()),
            )
        )
        items.add(
            uButton(
                CleanItem.PRES_MODE,
                getString(R.string.VlalCleanPresMode),
                subtext = getString(R.string.VlalCleanPresModeInfo),
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalCleanShotsInfo)))
    }

    private fun maskStyleLabel(style: Int): String = if (style == CleanShotConfig.STYLE_SOLID) {
        getString(R.string.VlalCleanStyleSolid)
    } else {
        getString(R.string.VlalCleanStyleBlur)
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            CleanItem.AUTO.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { CleanShotConfig.setAutoClean(it) }
            CleanItem.MASK_HEADER.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { CleanShotConfig.setMaskHeader(it) }
            CleanItem.MASK_INPUT.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { CleanShotConfig.setMaskInput(it) }
            CleanItem.MASK_KEYBOARD.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { CleanShotConfig.setMaskKeyboard(it) }
            CleanItem.FRAME.ordinal + 1 -> toggleBooleanSettingAndRefresh(item) { CleanShotConfig.setFrame(it) }
            CleanItem.MASK_STYLE.ordinal + 1 -> {
                val options = arrayOf(
                    getString(R.string.VlalCleanStyleBlur),
                    getString(R.string.VlalCleanStyleSolid),
                )
                showListDialog(item, options, getString(R.string.VlalCleanMaskStyle), CleanShotConfig.getMaskStyle()) { index ->
                    CleanShotConfig.setMaskStyle(index)
                }
            }
        }
    }
}
