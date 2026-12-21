package com.exteragram.messenger.vlalgram

import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.DialogObject
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Личный стиль одного чата: акцент, пузыри, тема, шапка, алиас, реакции, копирование. */
class ChatStylePreferencesActivity : BasePreferencesActivity() {

    private enum class StyleItem {
        PREVIEW,
        ACCENT,
        BUBBLE,
        THEME,
        HEADER,
        AVATAR,
        ALIAS,
        REACTIONS,
        COPY,
        RESET
    }

    private var dialogId: Long = 0L
    private var style: ChatStyleConfig.Style = ChatStyleConfig.Style()
    private lateinit var previewCell: ChatStylePreviewCell

    override fun onFragmentCreate(): Boolean {
        dialogId = arguments?.getLong(ARG_DIALOG_ID, 0L) ?: 0L
        style = ChatStyleConfig.getStyle(dialogId)
        return super.onFragmentCreate()
    }

    override fun getTitle(): String = getString(R.string.VlalChatStyleTitle)

    override fun createView(context: Context): View {
        previewCell = ChatStylePreviewCell(context)
        previewCell.setStyle(style)
        return super.createView(context)
    }

    private fun colorLabels(): Array<String> = arrayOf(
        getString(R.string.VlalChatStyleDefault),
        getString(R.string.VlalChatStyleBlue),
        getString(R.string.VlalChatStyleGreen),
        getString(R.string.VlalChatStylePurple),
        getString(R.string.VlalChatStyleOrange),
        getString(R.string.VlalChatStyleRed),
        getString(R.string.VlalChatStylePink),
        getString(R.string.VlalChatStyleTeal),
    )

    private fun themeLabel(theme: Int): String = when (theme) {
        ChatStyleConfig.THEME_LIGHT -> getString(R.string.VlalChatStyleThemeLight)
        ChatStyleConfig.THEME_DARK -> getString(R.string.VlalChatStyleThemeDark)
        else -> getString(R.string.VlalChatStyleThemeSystem)
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustom(StyleItem.PREVIEW.ordinal + 1, previewCell))
        items.add(
            uButton(
                StyleItem.ACCENT,
                getString(R.string.VlalChatStyleAccent),
                value = colorLabels()[style.accent.coerceIn(0, 7)],
                subtext = getString(R.string.VlalChatStyleAccentInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.BUBBLE,
                getString(R.string.VlalChatStyleBubble),
                value = colorLabels()[style.bubble.coerceIn(0, 7)],
                subtext = getString(R.string.VlalChatStyleBubbleInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.THEME,
                getString(R.string.VlalChatStyleTheme),
                value = themeLabel(style.theme),
            )
        )
        items.add(
            uCheck(
                StyleItem.HEADER,
                getString(R.string.VlalChatStyleHeader),
                style.maskHeader,
                subtext = getString(R.string.VlalChatStyleHeaderInfo),
            )
        )
        items.add(
            uCheck(
                StyleItem.AVATAR,
                getString(R.string.VlalChatStyleAvatar),
                style.avatarInBubble,
                subtext = getString(R.string.VlalChatStyleAvatarInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.ALIAS,
                getString(R.string.VlalChatStyleAlias),
                value = style.alias.takeIf { it.isNotBlank() } ?: getString(R.string.VlalChatStyleDefault),
                subtext = getString(R.string.VlalChatStyleAliasInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.REACTIONS,
                getString(R.string.VlalChatStyleReactions),
                value = style.reactions.takeIf { it.isNotBlank() } ?: getString(R.string.VlalChatStyleDefault),
                subtext = getString(R.string.VlalChatStyleReactionsInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.COPY,
                getString(R.string.VlalChatStyleCopy),
                R.drawable.msg_copy,
                subtext = getString(R.string.VlalChatStyleCopyInfo),
            )
        )
        items.add(
            uButton(
                StyleItem.RESET,
                getString(R.string.VlalChatStyleReset),
                R.drawable.msg_delete,
                red = true,
                showDivider = false,
            )
        )
        items.add(UItem.asShadow(getString(R.string.VlalChatStyleInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            StyleItem.ACCENT.ordinal + 1 -> showListDialog(
                item, colorLabels(), getString(R.string.VlalChatStyleAccent), style.accent
            ) { style.accent = it; saveAndRefresh() }
            StyleItem.BUBBLE.ordinal + 1 -> showListDialog(
                item, colorLabels(), getString(R.string.VlalChatStyleBubble), style.bubble
            ) { style.bubble = it; saveAndRefresh() }
            StyleItem.THEME.ordinal + 1 -> {
                val options = arrayOf(
                    getString(R.string.VlalChatStyleThemeSystem),
                    getString(R.string.VlalChatStyleThemeLight),
                    getString(R.string.VlalChatStyleThemeDark),
                )
                showListDialog(item, options, getString(R.string.VlalChatStyleTheme), style.theme) {
                    style.theme = it
                    saveAndRefresh()
                }
            }
            StyleItem.HEADER.ordinal + 1 -> {
                style.maskHeader = !style.maskHeader
                saveAndRefresh()
            }
            StyleItem.AVATAR.ordinal + 1 -> {
                style.avatarInBubble = !style.avatarInBubble
                saveAndRefresh()
            }
            StyleItem.ALIAS.ordinal + 1 -> showTextDialog(
                getString(R.string.VlalChatStyleAlias), style.alias
            ) { style.alias = it; saveAndRefresh() }
            StyleItem.REACTIONS.ordinal + 1 -> showTextDialog(
                getString(R.string.VlalChatStyleReactions), style.reactions
            ) { style.reactions = it; saveAndRefresh() }
            StyleItem.COPY.ordinal + 1 -> showCopyDialog()
            StyleItem.RESET.ordinal + 1 -> {
                style = ChatStyleConfig.Style()
                ChatStyleConfig.resetStyle(dialogId)
                previewCell.setStyle(style)
                listView.adapter?.update(true)
            }
        }
    }

    private fun saveAndRefresh() {
        ChatStyleConfig.saveStyle(dialogId, style)
        previewCell.setStyle(style)
        listView.adapter?.update(true)
    }

    private fun showTextDialog(title: String, current: String, onDone: (String) -> Unit) {
        val activityContext = context ?: return
        val input = createInput(activityContext, title, current)
        val container = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            addView(input, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24f, 0f, 24f, 10f))
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(title)
            .makeCustomMaxHeight()
            .setView(container)
            .setWidth(AndroidUtilities.dp(292f))
            .setPositiveButton(getString(R.string.Done)) { dialog, _ ->
                onDone(input.text?.toString()?.trim().orEmpty())
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showCopyDialog() {
        val activityContext = context ?: return
        val ids = ArrayList<Long>()
        val labels = ArrayList<String>()
        for (dialog in messagesController.getDialogs(0)) {
            if (dialog == null || DialogObject.isFolderDialogId(dialog.id)) continue
            if (dialog.id == dialogId) continue
            ids.add(dialog.id)
            labels.add(messagesController.getPeerName(dialog.id) ?: dialog.id.toString())
            if (ids.size >= 80) break
        }
        if (ids.isEmpty()) {
            AlertDialog.Builder(activityContext, resourceProvider)
                .setTitle(getString(R.string.VlalChatStyleCopy))
                .setMessage(getString(R.string.VlalChatStyleNoChats))
                .setPositiveButton(getString(R.string.OK), null)
                .show()
            return
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalChatStyleCopy))
            .setItems(labels.toTypedArray()) { _, which ->
                ChatStyleConfig.copyStyle(ids[which], dialogId)
                style = ChatStyleConfig.getStyle(dialogId)
                previewCell.setStyle(style)
                listView.adapter?.update(true)
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun createInput(context: Context, hint: CharSequence, value: String): EditTextBoldCursor {
        return EditTextBoldCursor(context).apply {
            lineYFix = true
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18f)
            setText(value)
            setHintText(hint)
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider))
            setHintColor(Theme.getColor(Theme.key_groupcreate_hintText, resourceProvider))
            isFocusable = true
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            background = null
            setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourceProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourceProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourceProvider)
            )
            setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourceProvider))
            setPadding(0, AndroidUtilities.dp(6f), 0, AndroidUtilities.dp(6f))
        }
    }

    companion object {
        private const val ARG_DIALOG_ID = "dialog_id"

        @JvmStatic
        fun create(dialogId: Long): ChatStylePreferencesActivity {
            return ChatStylePreferencesActivity().apply {
                arguments = Bundle().apply { putLong(ARG_DIALOG_ID, dialogId) }
            }
        }
    }
}
