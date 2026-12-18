package com.exteragram.messenger.vlalgram

import android.content.Context
import android.view.View
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

class SignaturePreferencesActivity : BasePreferencesActivity() {

    enum class SignatureItem {
        ENABLE,
        POSITION,
        QUOTE,
        RESET
    }

    companion object {
        private const val PREVIEW_ID = 100
        private const val EDITOR_ID = 101
    }

    private lateinit var previewCell: SignaturePreviewCell
    private lateinit var editorCell: SignatureEditorCell

    override fun getTitle(): String = getString(R.string.SignatureTitle)

    override fun createView(context: Context): View {
        previewCell = SignaturePreviewCell(context)
        editorCell = SignatureEditorCell(context, this, resourceProvider).also { cell ->
            cell.setChangeListener { previewCell.refreshPreview() }
        }
        return super.createView(context)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustom(PREVIEW_ID, previewCell))
        items.add(
            uCheck(
                SignatureItem.ENABLE,
                getString(R.string.SignatureEnable),
                SignatureConfig.isEnabled(),
            )
        )
        items.add(UItem.asCustom(EDITOR_ID, editorCell))
        items.add(
            uButton(
                SignatureItem.POSITION,
                getString(R.string.SignaturePosition),
                value = getString(
                    if (SignatureConfig.getPosition() == SignatureConfig.POSITION_BOTTOM)
                        R.string.SignaturePositionBottom else R.string.SignaturePositionTop
                ),
            )
        )
        items.add(
            uCheck(
                SignatureItem.QUOTE,
                getString(R.string.SignatureQuote),
                SignatureConfig.isQuote(),
                subtext = getString(R.string.SignatureQuoteInfo),
            )
        )
        items.add(
            uButton(
                SignatureItem.RESET,
                getString(R.string.SignatureReset),
                R.drawable.msg_delete,
                red = true,
            )
        )
        items.add(UItem.asShadow(getString(R.string.SignatureInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            SignatureItem.ENABLE.ordinal + 1 -> {
                toggleBooleanSettingAndRefresh(item) { SignatureConfig.setEnabled(it) }
                previewCell.refreshPreview()
            }
            SignatureItem.POSITION.ordinal + 1 -> {
                val options = arrayOf(
                    getString(R.string.SignaturePositionTop),
                    getString(R.string.SignaturePositionBottom)
                )
                showListDialog(item, options, getString(R.string.SignaturePosition), SignatureConfig.getPosition()) { i ->
                    SignatureConfig.setPosition(i)
                    previewCell.refreshPreview()
                }
            }
            SignatureItem.QUOTE.ordinal + 1 -> {
                toggleBooleanSettingAndRefresh(item) { SignatureConfig.setQuote(it) }
                previewCell.refreshPreview()
            }
            SignatureItem.RESET.ordinal + 1 -> {
                SignatureConfig.reset()
                editorCell.reload()
                previewCell.refreshPreview()
                listView.adapter?.update(true)
            }
        }
    }
}
