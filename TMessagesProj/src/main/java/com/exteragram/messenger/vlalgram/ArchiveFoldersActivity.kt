package com.exteragram.messenger.vlalgram

import android.content.Context
import android.text.InputType
import android.util.TypedValue
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import com.exteragram.messenger.preferences.BasePreferencesActivity
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.DialogObject
import org.telegram.messenger.LocaleController.getString
import org.telegram.messenger.R
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.util.ArrayList

/** Управление папками архива: создание, переименование, вложенность и выбор чатов. */
class ArchiveFoldersActivity : BasePreferencesActivity() {

    private enum class ManageItem {
        CREATE
    }

    private var folders: ArrayList<ArchiveFolderStore.Folder> = ArrayList()

    override fun getTitle(): String = getString(R.string.VlalArchiveManage)

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        folders = ArchiveFolderStore.getFolders(currentAccount)
        items.add(
            uButton(
                ManageItem.CREATE,
                getString(R.string.VlalArchiveCreate),
                R.drawable.msg_add,
                accent = true,
            )
        )
        if (folders.isEmpty()) {
            items.add(UItem.asShadow(getString(R.string.VlalArchiveNoFolders)))
            return
        }
        for ((index, folder) in folders.withIndex()) {
            val title = if (folder.name.isBlank()) "—" else folder.name
            items.add(
                uButton(
                    FOLDER_BASE_ID + index,
                    title,
                    R.drawable.msg_archive,
                    value = "${getString(R.string.VlalArchiveFolderChats)}: ${folder.chatIds.size}",
                )
            )
        }
        items.add(UItem.asShadow(getString(R.string.VlalArchiveInfo)))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id == ManageItem.CREATE.ordinal + 1) {
            showNameDialog(null)
            return
        }
        val index = item.id - FOLDER_BASE_ID
        if (index !in folders.indices) return
        showFolderActions(folders[index])
    }

    private fun showFolderActions(folder: ArchiveFolderStore.Folder) {
        val activityContext = context ?: return
        val actions = arrayOf(
            getString(R.string.VlalArchiveRename),
            getString(R.string.VlalArchiveParent),
            getString(R.string.VlalArchiveSelectChats),
            getString(R.string.VlalArchiveDelete),
        )
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(folder.name)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> showNameDialog(folder)
                    1 -> showParentDialog(folder)
                    2 -> showChatsDialog(folder)
                    3 -> confirmDelete(folder)
                }
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showNameDialog(folder: ArchiveFolderStore.Folder?) {
        val activityContext = context ?: return
        val input = createInput(
            activityContext,
            getString(R.string.VlalArchiveFolderName),
            folder?.name ?: "",
        )
        val container = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            addView(input, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 24f, 0f, 24f, 10f))
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(if (folder == null) getString(R.string.VlalArchiveCreate) else getString(R.string.VlalArchiveRename))
            .makeCustomMaxHeight()
            .setView(container)
            .setWidth(AndroidUtilities.dp(292f))
            .setPositiveButton(getString(R.string.Done)) { dialog, _ ->
                val name = input.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    AndroidUtilities.shakeView(input)
                    return@setPositiveButton
                }
                if (folder == null) {
                    ArchiveFolderStore.createFolder(currentAccount, name, "", 0)
                } else {
                    ArchiveFolderStore.renameFolder(currentAccount, folder.id, name)
                }
                dialog.dismiss()
                refresh()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showParentDialog(folder: ArchiveFolderStore.Folder) {
        val activityContext = context ?: return
        val options = ArrayList<String>()
        val ids = ArrayList<String>()
        options.add(getString(R.string.VlalArchiveRoot))
        ids.add("")
        for (candidate in folders) {
            if (candidate.id == folder.id) continue
            if (ArchiveFolderStore.isDescendant(currentAccount, candidate.id, folder.id)) continue
            options.add(candidate.name)
            ids.add(candidate.id)
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalArchiveParent))
            .setItems(options.toTypedArray()) { _, which ->
                ArchiveFolderStore.setParent(currentAccount, folder.id, ids[which])
                refresh()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun showChatsDialog(folder: ArchiveFolderStore.Folder) {
        val activityContext = context ?: return
        val chats = ArrayList<TLRPC.Dialog>()
        for (dialog in messagesController.getDialogs(1)) {
            if (dialog == null || DialogObject.isFolderDialogId(dialog.id)) continue
            chats.add(dialog)
        }
        if (chats.isEmpty()) {
            AlertDialog.Builder(activityContext, resourceProvider)
                .setTitle(getString(R.string.VlalArchiveSelectChats))
                .setMessage(getString(R.string.VlalArchiveEmpty))
                .setPositiveButton(getString(R.string.OK), null)
                .show()
            return
        }
        val checkBoxes = ArrayList<CheckBox>()
        val listLayout = LinearLayout(activityContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(20f), AndroidUtilities.dp(8f), AndroidUtilities.dp(20f), AndroidUtilities.dp(8f))
        }
        val selected = ArchiveFolderStore.getFolderChats(currentAccount, folder.id)
        for (dialog in chats) {
            val box = CheckBox(activityContext)
            box.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourceProvider))
            box.text = messagesController.getPeerName(dialog.id) ?: dialog.id.toString()
            box.isChecked = selected.contains(dialog.id)
            box.tag = dialog.id
            listLayout.addView(box, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 0f, 0f, 4f))
            checkBoxes.add(box)
        }
        val scroll = ScrollView(activityContext).apply {
            addView(listLayout)
        }
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle("${folder.name} · ${getString(R.string.VlalArchiveSelectChats)}")
            .makeCustomMaxHeight()
            .setView(scroll)
            .setPositiveButton(getString(R.string.Done)) { dialog, _ ->
                val chosen = HashSet<Long>()
                for (box in checkBoxes) {
                    if (box.isChecked) chosen.add(box.tag as Long)
                }
                ArchiveFolderStore.setFolderChats(currentAccount, folder.id, chosen)
                dialog.dismiss()
                refresh()
            }
            .setNegativeButton(getString(R.string.Cancel), null)
            .show()
    }

    private fun confirmDelete(folder: ArchiveFolderStore.Folder) {
        val activityContext = context ?: return
        AlertDialog.Builder(activityContext, resourceProvider)
            .setTitle(getString(R.string.VlalArchiveDelete))
            .setMessage(folder.name)
            .setPositiveButton(getString(R.string.Delete)) { dialog, _ ->
                ArchiveFolderStore.deleteFolder(currentAccount, folder.id)
                dialog.dismiss()
                refresh()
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

    private fun refresh() {
        listView?.adapter?.update(true)
    }

    private companion object {
        const val FOLDER_BASE_ID = 1000
    }
}
