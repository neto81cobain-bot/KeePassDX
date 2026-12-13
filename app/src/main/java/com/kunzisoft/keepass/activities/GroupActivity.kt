/*
 * Copyright 2019 Jeremy Jamet / Kunzisoft.
 *     
 * This file is part of KeePassDX.
 *
 *  KeePassDX is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  KeePassDX is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with KeePassDX.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.kunzisoft.keepass.activities

import android.app.Activity
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.graphics.PorterDuff
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.view.ActionMode
import androidx.appcompat.widget.Toolbar
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker.Builder
import com.kunzisoft.keepass.BuildConfig
import com.kunzisoft.keepass.R
import com.kunzisoft.keepass.activities.dialogs.GroupDialogFragment
import com.kunzisoft.keepass.activities.dialogs.GroupEditDialogFragment
import com.kunzisoft.keepass.activities.dialogs.MainCredentialDialogFragment
import com.kunzisoft.keepass.activities.dialogs.SortDialogFragment
import com.kunzisoft.keepass.activities.fragments.GroupFragment
import com.kunzisoft.keepass.activities.fragments.SearchFragment
import com.kunzisoft.keepass.activities.helpers.ExternalFileHelper
import com.kunzisoft.keepass.activities.helpers.ExternalFileHelper.createDatabaseFile
import com.kunzisoft.keepass.activities.helpers.ExternalFileHelper.openFile
import com.kunzisoft.keepass.activities.helpers.ExternalFileHelper.registerCreateDatabaseFile
import com.kunzisoft.keepass.activities.helpers.ExternalFileHelper.registerOpenFile
import com.kunzisoft.keepass.activities.legacy.DatabaseLockActivity
import com.kunzisoft.keepass.adapters.BreadcrumbAdapter
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper.addSearchInfo
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper.buildSpecialModeResponseAndSetResult
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper.removeInfo
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper.removeModes
import com.kunzisoft.keepass.credentialprovider.EntrySelectionHelper.retrieveSearchInfo
import com.kunzisoft.keepass.credentialprovider.SpecialMode
import com.kunzisoft.keepass.credentialprovider.TypeMode
import com.kunzisoft.keepass.credentialprovider.UserVerificationActionType
import com.kunzisoft.keepass.credentialprovider.UserVerificationData
import com.kunzisoft.keepass.credentialprovider.UserVerificationHelper.Companion.checkUserVerification
import com.kunzisoft.keepass.credentialprovider.passkey.util.PasskeyHelper.buildPasskeyResponseAndSetResult
import com.kunzisoft.keepass.credentialprovider.passkey.util.PasswordHelper.buildPasswordResponseAndSetResult
import com.kunzisoft.keepass.database.ContextualDatabase
import com.kunzisoft.keepass.database.element.DateInstant
import com.kunzisoft.keepass.database.element.EntryId
import com.kunzisoft.keepass.database.exception.AppOriginSignatureMismatchException
import com.kunzisoft.keepass.database.exception.RegisterInReadOnlyDatabaseException
import com.kunzisoft.keepass.database.helper.SearchHelper
import com.kunzisoft.keepass.education.GroupActivityEducation
import com.kunzisoft.keepass.model.DataTime
import com.kunzisoft.keepass.model.EntryInfo
import com.kunzisoft.keepass.model.GroupInfo
import com.kunzisoft.keepass.model.NodeInfo
import com.kunzisoft.keepass.model.RegisterInfo
import com.kunzisoft.keepass.model.SearchInfo
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_COPY_NODES_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_MOVE_NODES_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_TOUCH_ENTRY_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_TOUCH_GROUP_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_UPDATE_ENTRY_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.ACTION_DATABASE_UPDATE_GROUP_TASK
import com.kunzisoft.keepass.services.DatabaseTaskNotificationService.Companion.getNewEntry
import com.kunzisoft.keepass.settings.PreferencesUtil
import com.kunzisoft.keepass.settings.SettingsActivity
import com.kunzisoft.keepass.tasks.ActionRunnable
import com.kunzisoft.keepass.timeout.TimeoutHelper
import com.kunzisoft.keepass.utils.AppUtil.isContributingUser
import com.kunzisoft.keepass.utils.AppUtil.openContributionLink
import com.kunzisoft.keepass.utils.KeyboardUtil.hideKeyboard
import com.kunzisoft.keepass.utils.TimeUtil.datePickerToDataDate
import com.kunzisoft.keepass.view.AddNodeButtonView
import com.kunzisoft.keepass.view.NavigationDatabaseView
import com.kunzisoft.keepass.view.ToolbarAction
import com.kunzisoft.keepass.view.WindowInsetPosition
import com.kunzisoft.keepass.view.applyWindowInsets
import com.kunzisoft.keepass.view.hideByFading
import com.kunzisoft.keepass.view.setTransparentNavigationBar
import com.kunzisoft.keepass.view.showByFading
import com.kunzisoft.keepass.view.showError
import com.kunzisoft.keepass.view.toastError
import com.kunzisoft.keepass.view.updateButtonPaddingStart
import com.kunzisoft.keepass.viewmodels.GroupEditViewModel
import com.kunzisoft.keepass.viewmodels.GroupViewModel
import com.kunzisoft.keepass.viewmodels.GroupViewModel.NodeActionMode
import com.kunzisoft.keepass.viewmodels.MainCredentialDialogViewModel
import com.kunzisoft.keepass.viewmodels.NodeEditViewModel
import com.kunzisoft.keepass.viewmodels.SearchViewModel
import com.kunzisoft.keepass.viewmodels.UserVerificationViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import java.util.EnumSet


class GroupActivity : DatabaseLockActivity() {

    // Views
    private var header: ViewGroup? = null
    private var footer: ViewGroup? = null
    private var drawerLayout: DrawerLayout? = null
    private var constraintLayout: ConstraintLayout? = null
    private var databaseNavView: NavigationDatabaseView? = null
    private var coordinatorLayout: CoordinatorLayout? = null
    private var coordinatorError: CoordinatorLayout? = null
    private var lockView: View? = null
    private var toolbar: Toolbar? = null
    private var databaseModifiedView: ImageView? = null
    private var databaseColorView: ImageView? = null
    private var databaseNameView: TextView? = null
    private var toolbarAction: ToolbarAction? = null
    private var numberChildrenView: TextView? = null
    private var addNodeButtonView: AddNodeButtonView? = null
    private var breadcrumbListView: RecyclerView? = null
    private var searchView: ViewGroup? = null
    private var loadingView: ProgressBar? = null

    private val mGroupViewModel: GroupViewModel by viewModels()
    private val mGroupEditViewModel: GroupEditViewModel by viewModels()
    private val mSearchViewModel: SearchViewModel by viewModels()
    private val mMainCredentialDialogViewModel: MainCredentialDialogViewModel by viewModels()
    private val mUserVerificationViewModel: UserVerificationViewModel by viewModels()

    private val mGroupActivityEducation = GroupActivityEducation(this)

    private var mBreadcrumbAdapter: BreadcrumbAdapter? = null

    private var activeActionMode: ActionMode? = null

    // Manage "merge from" and "save to"
    private var openDatabaseToMergeFileResultLauncher: ExternalFileHelper.OpenFileResultLauncher = registerOpenFile { uri ->
        launchDialogToAskMainCredential(uri)
    }
    private var createDatabaseBackupFileResultLauncher: ActivityResultLauncher<String> = registerCreateDatabaseFile { uri ->
        uri?.let {
            saveDatabaseTo(it)
        }
    }

    // QuackGuard: importacao de CSV
    private var openCsvResultLauncher: ExternalFileHelper.OpenFileResultLauncher = registerOpenFile { uri ->
        uri?.let { startCsvImport(it) }
    }

    private val mEntryActivityResultLauncher = EntryEditActivity.registerForEntryResult(this) { entryId ->
        entryId?.let {
            // Simply refresh the list when entry is updated
            loadGroup()
        } ?: Log.e(this.javaClass.name, "Entry cannot be retrieved in Activity Result")
    }

    private val actionModeCallback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            mGroupViewModel.onActionCreated()
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            val database = mDatabase ?: return false
            val state = mGroupViewModel.nodeActionState.value
            val nodes = state.selectedNodes

            menu?.clear()
            when (state.nodeActionMode) {
                NodeActionMode.SELECTION -> {
                    mode?.menuInflater?.inflate(R.menu.node_menu, menu)

                    // Open and Edit for a single item
                    if (nodes.size == 1) {
                        // Edition
                        if (database.isReadOnly || mGroupViewModel.containsRecycleBin(
                                database, nodes.filterIsInstance<NodeInfo>())) {
                            menu?.removeItem(R.id.menu_edit)
                        }
                    } else {
                        menu?.removeItem(R.id.menu_open)
                        menu?.removeItem(R.id.menu_edit)
                    }

                    // Move
                    if (database.isReadOnly) {
                        menu?.removeItem(R.id.menu_move)
                    }

                    // Copy (not allowed for group)
                    if (database.isReadOnly
                        || nodes.any { it is GroupInfo }) {
                        menu?.removeItem(R.id.menu_copy)
                    }

                    // Deletion
                    if (database.isReadOnly || mGroupViewModel.containsRecycleBin(
                            database, nodes.filterIsInstance<NodeInfo>())) {
                        menu?.removeItem(R.id.menu_delete)
                    }
                }
                NodeActionMode.PASTE_FROM_COPY,
                NodeActionMode.PASTE_FROM_MOVE -> {
                    mode?.menuInflater?.inflate(R.menu.node_paste_menu, menu)
                }
                null -> {}
            }

            // Add the number of items selected in title
            mode?.title = nodes.size.toString()
            return true
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                R.id.menu_open -> {
                    mGroupViewModel.onOpenNodeClicked()
                    true
                }
                R.id.menu_edit -> {
                    mGroupViewModel.onEditNodeClicked()
                    true
                }
                R.id.menu_copy -> {
                    mGroupViewModel.onCopyNodesClicked()
                    true
                }
                R.id.menu_move -> {
                    mGroupViewModel.onMoveNodesClicked()
                    true
                }
                R.id.menu_delete -> {
                    mGroupViewModel.onDeleteNodesClicked()
                    true
                }
                R.id.menu_paste -> {
                    mGroupViewModel.onPasteNodesClicked()
                    true
                }
                else -> false
            }
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            mGroupViewModel.onActionDestroyed()
            activeActionMode = null
        }
    }

    private var mIconSelectionActivityResultLauncher = IconPickerActivity.registerIconSelectionForResult(this) { icon ->
        // To create tree dialog for icon
        mGroupEditViewModel.selectIcon(icon)
    }

    override fun manageDatabaseInfo(): Boolean = true

    override fun errorCoordinatorView(): View? = coordinatorError

    /**
     * QuackGuard: mostra a nota de saude das senhas e os pontos por corrigir senhas fracas/repetidas
     */
    private fun showPasswordHealth() {
        val database = mDatabase ?: return
        val report = com.kunzisoft.keepass.utils.PasswordHealth.analyze(this, database)

        val prefs = getSharedPreferences("quackguard", Context.MODE_PRIVATE)
        val lastProblems = prefs.getInt("last_problems", -1)
        var points = prefs.getInt("points", 0)
        if (lastProblems > report.problemCount) {
            points += (lastProblems - report.problemCount) * 10
        }
        prefs.edit()
            .putInt("last_problems", report.problemCount)
            .putInt("points", points)
            .apply()

        val pad = (20 * resources.displayMetrics.density).toInt()
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad, pad, 0)
        }
        layout.addView(android.widget.ImageView(this).apply {
            setImageResource(
                if (report.problemCount == 0) R.drawable.duck_guard_ok
                else R.drawable.duck_guard_alert
            )
            layoutParams = android.widget.LinearLayout.LayoutParams(
                (96 * resources.displayMetrics.density).toInt(),
                (96 * resources.displayMetrics.density).toInt()
            )
        })
        fun addText(text: String, sizeSp: Float, bold: Boolean = false) {
            layout.addView(TextView(this).apply {
                this.text = text
                textSize = sizeSp
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, 0, 0, pad / 2)
            })
        }
        addText("${report.score}/100", 40f, true)
        addText("${report.total} senhas analisadas  ·  $points pontos", 14f)
        if (report.problemCount == 0) {
            addText("Tudo certo. Nenhuma fraca, repetida ou vazada.", 16f)
        } else {
            if (report.leaked.isNotEmpty())
                addText("Vazadas (${report.leaked.size}): " +
                        report.leaked.take(8).joinToString(", ") +
                        "\nEssas senhas estão em listas públicas de vazamentos. Troque agora.", 14f)
            if (report.repeated.isNotEmpty())
                addText("Repetidas (${report.repeated.size}): " +
                        report.repeated.take(8).joinToString(", "), 14f)
            if (report.weak.isNotEmpty())
                addText("Fracas (${report.weak.size}): " +
                        report.weak.take(8).joinToString(", "), 14f)
            if (report.empty.isNotEmpty())
                addText("Sem senha (${report.empty.size}): " +
                        report.empty.take(8).joinToString(", "), 14f)
            addText("Troque cada uma por uma senha única e ganhe 10 pontos.", 13f)
        }

        addText("Conferido offline contra as 10 mil senhas mais vazadas.", 12f)
        val builder = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.password_health_title)
            .setView(layout)
            .setPositiveButton(android.R.string.ok, null)
        if (com.kunzisoft.keepass.utils.LeakCheck.available) {
            builder.setNeutralButton("Verificar online") { _, _ -> runOnlineLeakCheck(report.sha1) }
        }
        builder.show()
    }

    /** Versao PC: confere no Have I Been Pwned so com 5 caracteres do hash (k-anonymity). */
    private fun runOnlineLeakCheck(hashes: List<Pair<String, String>>) {
        android.widget.Toast.makeText(this, "Verificando vazamentos…", android.widget.Toast.LENGTH_SHORT).show()
        Thread {
            val result = try {
                com.kunzisoft.keepass.utils.LeakCheck.check(hashes)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                val msg = when {
                    result == null -> "Sem internet ou serviço fora do ar. Tente de novo."
                    result.isEmpty() -> "Nenhuma senha apareceu em vazamentos conhecidos."
                    else -> "Vazadas (${result.size}): " + result.take(12).joinToString(", ") +
                        "\n\nTroque essas senhas agora."
                }
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Vazamentos online")
                    .setMessage(msg)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
        }.start()
    }

    private var mAgoraShown = false

    private fun showCategoriesDialog() {
        mDatabase?.let { database ->
            com.kunzisoft.keepass.utils.QuackGuardTools.showCategories(
                this@GroupActivity, database
            ) { entry ->
                EntryActivity.launch(
                    activity = this@GroupActivity,
                    database = database,
                    entryId = entry.nodeId,
                    activityResultLauncher = mEntryActivityResultLauncher
                )
            }
        }
    }

    private fun showAgoraOnce(database: ContextualDatabase) {
        if (mAgoraShown || isFinishing || !database.loaded
            || mSpecialMode != SpecialMode.DEFAULT) return
        mAgoraShown = true
        com.kunzisoft.keepass.utils.QuackGuardTools.showAgora(
            this, database,
            onCategories = { showCategoriesDialog() },
            onHealth = { showPasswordHealth() }
        )
    }

    // ------------------------------------------------------------------ QuackGuard: cabecalho e barra inferior

    private var mQuackGroup: GroupInfo? = null
    private var mQuackBottomNav: com.google.android.material.bottomnavigation.BottomNavigationView? = null

    private fun setupQuackUi() {
        val nav = findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.quack_bottom_nav)
        mQuackBottomNav = nav
        nav?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    mDatabase?.rootGroup?.nodeId?.let { mGroupViewModel.loadGroup(it) }
                    true
                }
                R.id.nav_categories -> {
                    showCategoriesDialog()
                    false
                }
                R.id.nav_health -> {
                    showPasswordHealth()
                    false
                }
                R.id.nav_more -> {
                    showMoreDialog()
                    false
                }
                else -> false
            }
        }
        findViewById<View>(R.id.quack_health_card)?.setOnClickListener { showPasswordHealth() }
        findViewById<View>(R.id.quack_add_button)?.setOnClickListener { showAddByPlatform() }
    }

    private fun showMoreDialog() {
        val labels = arrayOf(
            "Gerador de frases",
            "Organizar em pastas",
            "Importar senhas",
            "Conectar ao PC (Wi-Fi)",
            "Adicionar senha por plataforma"
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Mais")
            .setItems(labels) { _, which ->
                when (which) {
                    0 -> com.kunzisoft.keepass.utils.QuackGuardTools.showPassphraseGenerator(this)
                    1 -> startOrganize()
                    2 -> com.kunzisoft.keepass.utils.QuackGuardTools.showImportGuide(this) {
                        openFile(openCsvResultLauncher)
                    }
                    3 -> mDatabase?.let {
                        com.kunzisoft.keepass.pcbridge.PcBridge.show(this, it)
                    }
                    4 -> showAddByPlatform()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Mostra o cabecalho "Agora" so na raiz do cofre e na tela normal (nao no modo autofill). */
    private fun updateQuackHeader() {
        val header = findViewById<View>(R.id.quack_header) ?: return
        val database = mDatabase
        val group = mQuackGroup
        val normal = mSpecialMode == SpecialMode.DEFAULT
        mQuackBottomNav?.visibility = if (normal) View.VISIBLE else View.GONE
        if (database == null || group == null || !database.loaded || !normal
            || database.rootGroup?.nodeId != group.nodeId) {
            header.visibility = View.GONE
            return
        }
        header.visibility = View.VISIBLE
        val report = com.kunzisoft.keepass.utils.PasswordHealth.analyze(this, database)
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        findViewById<TextView>(R.id.quack_greeting)?.text = when {
            hour < 5 -> "Boa madrugada"
            hour < 12 -> "Bom dia"
            hour < 18 -> "Boa tarde"
            else -> "Boa noite"
        }
        findViewById<TextView>(R.id.quack_subtitle)?.text =
            if (report.total == 0) "Cofre vazio. Importe suas senhas."
            else "${report.total} senhas protegidas, só neste celular"
        findViewById<TextView>(R.id.quack_score)?.text = "${report.score}"
        findViewById<TextView>(R.id.quack_health_detail)?.text = when {
            report.total == 0 -> "Nada para analisar ainda"
            report.problemCount == 0 -> "Tudo certo. Nenhuma senha fraca ou repetida."
            else -> "${report.leaked.size} vazadas · ${report.repeated.size} repetidas · ${report.weak.size} fracas\n" +
                    "Toque para ver quais"
        }
        findViewById<ImageView>(R.id.quack_duck)?.setImageResource(
            when {
                report.total == 0 -> R.drawable.duck_guard_sleep
                report.problemCount == 0 -> R.drawable.duck_guard_ok
                else -> R.drawable.duck_guard_alert
            }
        )
    }

    // ------------------------------------------------------------------ QuackGuard: adicionar por plataforma

    private fun showAddByPlatform() {
        val platforms = com.kunzisoft.keepass.utils.QuackGuardTools.PLATFORMS
        val labels = (platforms.map { it.name } + "Outra plataforma...").toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Qual plataforma?")
            .setItems(labels) { _, i ->
                if (i < platforms.size) askCredentials(platforms[i].name, platforms[i].url)
                else askPlatformName()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun askPlatformName() {
        val input = android.widget.EditText(this).apply { hint = "Nome da plataforma" }
        val pad = (20 * resources.displayMetrics.density).toInt()
        input.setPadding(pad, pad, pad, pad)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Outra plataforma")
            .setView(input)
            .setPositiveButton("Continuar") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) askCredentials(name, "")
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun askCredentials(title: String, url: String) {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }
        val userInput = android.widget.EditText(this).apply {
            hint = "Usuário ou e-mail"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val passInput = android.widget.EditText(this).apply {
            hint = "Senha"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
        val generate = android.widget.Button(this).apply {
            text = "Gerar senha forte"
            setOnClickListener {
                passInput.setText(com.kunzisoft.keepass.utils.QuackGuardTools.generatePassword())
            }
        }
        layout.addView(userInput)
        layout.addView(passInput)
        layout.addView(generate)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setView(layout)
            .setPositiveButton("Salvar") { _, _ ->
                createPlatformEntry(
                    title, url,
                    userInput.text.toString().trim(),
                    passInput.text.toString()
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun createPlatformEntry(title: String, url: String, user: String, pass: String) {
        val database = mDatabase ?: return
        val root = database.rootGroup ?: return
        val category = com.kunzisoft.keepass.utils.QuackGuardTools.categoryOf("$title $url")
        val target = (if (category != com.kunzisoft.keepass.utils.QuackGuardTools.OTHERS)
            rootChildGroup(database, category) else null) ?: root
        lifecycleScope.launch {
            val info = database.buildNewEntryInfo(target.nodeId)
            if (info != null) {
                info.title = title
                info.url = url
                info.username = user
                info.password = pass.toCharArray()
                mDatabaseViewModel.createEntry(target.nodeId, info, true)
                android.widget.Toast.makeText(
                    this@GroupActivity, "Senha do $title salva.", android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // ------------------------------------------------------------------ QuackGuard: organizar e importar

    private var mOrganizing = false
    private var mOrganizeCreate: ArrayDeque<String> = ArrayDeque()
    private var mOrganizeMove: ArrayDeque<Pair<String, List<EntryId>>> = ArrayDeque()

    private var mCsvImporting = false
    private var mCsvQueue: ArrayDeque<com.kunzisoft.keepass.utils.QuackGuardTools.CsvRow> = ArrayDeque()
    private var mCsvCount = 0
    private var mCsvUri: android.net.Uri? = null

    private fun rootChildGroup(database: ContextualDatabase, title: String) =
        database.rootGroup?.getChildGroups()?.firstOrNull { it.title == title }

    private fun startOrganize() {
        val database = mDatabase ?: return
        val plan = com.kunzisoft.keepass.utils.QuackGuardTools.planOrganization(database)
        if (plan.isEmpty()) {
            android.widget.Toast.makeText(this, "Nada para organizar.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val total = plan.sumOf { it.second.size }
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Organizar em pastas")
            .setMessage("Mover $total senhas para ${plan.size} pastas por categoria (Bancos, Redes sociais, Cripto...)? Dá pra mover de volta depois.")
            .setPositiveButton("Organizar") { _, _ ->
                mOrganizeMove = ArrayDeque(plan)
                mOrganizeCreate = ArrayDeque(
                    plan.map { it.first }.filter { rootChildGroup(database, it) == null }
                )
                mOrganizing = true
                organizeNext()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun organizeNext() {
        val database = mDatabase
        val rootId = database?.rootGroup?.nodeId
        if (database == null || rootId == null) {
            mOrganizing = false
            return
        }
        if (mOrganizeCreate.isNotEmpty()) {
            val name = mOrganizeCreate.removeFirst()
            mDatabaseViewModel.createGroup(rootId, GroupInfo().apply { title = name }, false)
            return
        }
        while (mOrganizeMove.isNotEmpty()) {
            val (name, ids) = mOrganizeMove.removeFirst()
            val target = rootChildGroup(database, name) ?: continue
            mDatabaseViewModel.moveNodes(
                target.nodeId,
                com.kunzisoft.keepass.database.element.node.Nodes(listEntriesIds = ids),
                false
            )
            return
        }
        mOrganizing = false
        mDatabaseViewModel.saveDatabase(true)
        android.widget.Toast.makeText(this, "Cofre organizado.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun startCsvImport(uri: android.net.Uri) {
        val database = mDatabase ?: return
        val text = try {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
            null
        }
        val rows = text?.let { com.kunzisoft.keepass.utils.QuackGuardTools.csvToRows(it) } ?: emptyList()
        if (rows.isEmpty()) {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Importar senhas")
                .setMessage("Não consegui ler senhas nesse arquivo. Ele precisa ser um CSV exportado do Google ou da Samsung, com a coluna de senha.")
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Importar senhas")
            .setMessage("Importar ${rows.size} senhas para a pasta Importadas?")
            .setPositiveButton("Importar") { _, _ ->
                mCsvQueue = ArrayDeque(rows)
                mCsvCount = 0
                mCsvUri = uri
                mCsvImporting = true
                val rootId = database.rootGroup?.nodeId
                if (rootChildGroup(database, CSV_GROUP) == null && rootId != null) {
                    mDatabaseViewModel.createGroup(rootId, GroupInfo().apply { title = CSV_GROUP }, false)
                } else {
                    importNext()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun importNext() {
        val database = mDatabase
        val group = database?.let { rootChildGroup(it, CSV_GROUP) }
        if (database == null || group == null) {
            mCsvImporting = false
            return
        }
        if (mCsvQueue.isEmpty()) {
            mCsvImporting = false
            mDatabaseViewModel.saveDatabase(true)
            var deleted = false
            mCsvUri?.let { uri ->
                deleted = try {
                    android.provider.DocumentsContract.deleteDocument(contentResolver, uri)
                } catch (e: Exception) {
                    false
                }
            }
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Importação concluída")
                .setMessage("$mCsvCount senhas importadas.\n\n" +
                        if (deleted) "O CSV foi apagado."
                        else "APAGUE o arquivo CSV agora (ele está sem proteção) e esvazie a lixeira.")
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        val row = mCsvQueue.removeFirst()
        lifecycleScope.launch {
            val info = database.buildNewEntryInfo(group.nodeId)
            if (info == null) {
                importNext()
            } else {
                info.title = row.title
                info.username = row.username
                info.password = row.password.toCharArray()
                info.url = row.url
                info.notes = row.note
                mDatabaseViewModel.createEntry(group.nodeId, info, false)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Construct main view
        setContentView(layoutInflater.inflate(R.layout.activity_group, null))

        // Initialize views
        header = findViewById(R.id.activity_group_header)
        footer = findViewById(R.id.activity_group_footer)
        drawerLayout = findViewById(R.id.drawer_layout)
        constraintLayout = findViewById(R.id.activity_group_container_view)
        databaseNavView = findViewById(R.id.database_nav_view)
        coordinatorLayout = findViewById(R.id.group_coordinator)
        coordinatorError = findViewById(R.id.error_coordinator)
        numberChildrenView = findViewById(R.id.group_numbers)
        addNodeButtonView = findViewById(R.id.add_node_button)
        toolbar = findViewById(R.id.toolbar)
        databaseModifiedView = findViewById(R.id.database_modified)
        databaseColorView = findViewById(R.id.database_color)
        databaseNameView = findViewById(R.id.database_name)
        breadcrumbListView = findViewById(R.id.breadcrumb_list)
        searchView = findViewById(R.id.search_content_view)
        toolbarAction = findViewById(R.id.toolbar_action)
        lockView = findViewById(R.id.lock_button)
        loadingView = findViewById(R.id.loading)
        setupQuackUi()

        // To apply fit window with transparency
        setTransparentNavigationBar(applyToStatusBar = true) {
            constraintLayout?.applyWindowInsets(EnumSet.of(
                WindowInsetPosition.TOP_MARGINS,
                WindowInsetPosition.BOTTOM_MARGINS,
                WindowInsetPosition.START_MARGINS,
                WindowInsetPosition.END_MARGINS,
            ))
            // The background of the drawer is meant to overlap system bars, so use padding
            databaseNavView?.applyWindowInsets(EnumSet.of(
                WindowInsetPosition.TOP_PADDING,
                WindowInsetPosition.BOTTOM_PADDING,
                // Only on the start side, since the drawer is anchored to one side of the screen
                WindowInsetPosition.START_PADDING,
            ))
        }

        lockView?.setOnClickListener {
            lockAndExit()
        }

        toolbar?.title = ""
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open, R.string.navigation_drawer_close
        )
        drawerLayout?.addDrawerListener(toggle)
        toggle.syncState()

        // Menu in drawer
        databaseNavView?.apply {
            inflateMenu(R.menu.settings)
            inflateMenu(R.menu.database_extra)
            inflateMenu(R.menu.about)
            inflateMenu(R.menu.contribute)
            setNavigationItemSelectedListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.menu_app_settings -> {
                        // To avoid flickering when launch settings in a LockingActivity
                        SettingsActivity.launch(this@GroupActivity, true)
                    }
                    R.id.menu_merge_from -> {
                        if (mDatabaseAllowUserVerification) {
                            checkUserVerification(
                                userVerificationViewModel = mUserVerificationViewModel,
                                dataToVerify = UserVerificationData(
                                    actionType = UserVerificationActionType.MERGE_FROM_DATABASE,
                                    database = mDatabase
                                )
                            )
                        } else {
                            // Open document picker directly without verification
                            openFile(openDatabaseToMergeFileResultLauncher)
                        }
                    }
                    R.id.menu_save_copy_to -> {
                        if (mDatabaseAllowUserVerification) {
                            checkUserVerification(
                                userVerificationViewModel = mUserVerificationViewModel,
                                dataToVerify = UserVerificationData(
                                    actionType = UserVerificationActionType.SAVE_DATABASE_COPY_TO,
                                    database = mDatabase
                                )
                            )
                        } else {
                            // Create document directly without verification
                            createDatabaseBackupFile()
                        }
                    }
                    R.id.menu_password_health -> {
                        showPasswordHealth()
                    }
                    R.id.menu_categories -> {
                        showCategoriesDialog()
                    }
                    R.id.menu_passphrase -> {
                        com.kunzisoft.keepass.utils.QuackGuardTools.showPassphraseGenerator(this@GroupActivity)
                    }
                    R.id.menu_import_guide -> {
                        com.kunzisoft.keepass.utils.QuackGuardTools.showImportGuide(this@GroupActivity) {
                            openFile(openCsvResultLauncher)
                        }
                    }
                    R.id.menu_organize -> {
                        startOrganize()
                    }
                    R.id.menu_pc_bridge -> {
                        mDatabase?.let { database ->
                            com.kunzisoft.keepass.pcbridge.PcBridge.show(this@GroupActivity, database)
                        }
                    }
                    R.id.menu_lock_all -> {
                        lockAndExit()
                    }
                    R.id.menu_contribute -> {
                        this@GroupActivity.openContributionLink()
                    }
                    R.id.menu_about -> {
                        startActivity(Intent(this@GroupActivity, AboutActivity::class.java))
                    }
                }
                false
            }
        }

        mGroupViewModel.assignPreferences()
        // Retrieve group if defined at launch
        manageIntent(intent)

        // Breadcrumb
        mBreadcrumbAdapter = BreadcrumbAdapter(this)

        // Initialize the fragment with the list
        var groupFragment =
            supportFragmentManager.findFragmentByTag(GROUP_FRAGMENT_TAG) as GroupFragment?
        if (groupFragment == null)
            groupFragment = GroupFragment()
        // Attach fragment to content view
        supportFragmentManager.beginTransaction().replace(
            R.id.nodes_list_fragment_container,
            groupFragment,
            GROUP_FRAGMENT_TAG
        ).commit()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                if (mSearchViewModel.isSearchActivated)
                    showSearch()
                launch {
                    mDatabaseViewModel.databaseMetadata.collect { metadata ->
                        if (metadata != null) {
                            val databaseName = metadata.name.let { name ->
                                if (name.isNullOrEmpty())
                                    getString(R.string.database) else name
                            }
                            databaseNavView?.setDatabaseName(databaseName)
                            databaseNameView?.text = databaseName

                            databaseNavView?.setDatabasePath(metadata.path)
                            databaseNavView?.setDatabaseVersion(metadata.version ?: "-")

                            val databaseIsModified = metadata.isModified
                            databaseNavView?.setDatabaseModifiedSinceLastLoading(databaseIsModified)
                            databaseModifiedView?.isVisible = databaseIsModified

                            val databaseColor = metadata.color
                            databaseNavView?.setDatabaseColor(databaseColor)
                            if (databaseColor != null) {
                                databaseColorView?.visibility = View.VISIBLE
                                databaseColorView?.setColorFilter(
                                    databaseColor,
                                    PorterDuff.Mode.SRC_IN
                                )
                            } else {
                                databaseColorView?.visibility = View.GONE
                            }
                        }
                    }
                }
                launch {
                    mGroupViewModel.groupUIState.collect { state ->
                        // Load
                        if (state.loaded)
                            loadingView?.hideByFading()
                        else
                            loadingView?.showByFading()
                        // Show Buttons
                        addNodeButtonView?.closeButtonIfOpen()
                        addNodeButtonView?.enableAddGroup(state.showAddGroupButton)
                        addNodeButtonView?.enableAddEntry(state.showAddGroupButton)
                        if (state.showAddNodeButton)
                            addNodeButtonView?.showButton()
                        else
                            addNodeButtonView?.hideButton()
                        invalidateOptionsMenu()
                    }
                }
                launch {
                    mGroupViewModel.groupUIState
                        .mapNotNull { it.breadcrumbs }
                        .distinctUntilChanged()
                        .collect { breadcrumbs ->
                            // Show BreadCrumbs
                            mBreadcrumbAdapter?.setNode(breadcrumbs)
                            breadcrumbListView?.scrollToPosition(breadcrumbs.size -1)
                        }
                }
                launch {
                    mGroupViewModel.groupUIState
                        .mapNotNull { it.group }
                        .distinctUntilChanged()
                        .collect { group ->
                            // Show current group
                            mQuackGroup = group
                            updateQuackHeader()
                            touchGroup(group)
                            mSearchViewModel.onMainGroupLoaded(mGroupViewModel.mainGroup)
                        }
                }
                launch {
                    mGroupViewModel.viewEvent.collect { event ->
                        when (event) {
                            is GroupViewModel.GroupEvent.OpenGroup -> {
                                mGroupViewModel.loadGroup(event.groupId)
                            }
                            is GroupViewModel.GroupEvent.OpenEntry -> {
                                mDatabase?.let { database ->
                                    val entry = event.entry
                                    EntrySelectionHelper.doSpecialAction(
                                        activity = this@GroupActivity,
                                        defaultAction = {
                                            EntryActivity.launch(
                                                activity = this@GroupActivity,
                                                database = database,
                                                entryId = entry.nodeId,
                                                activityResultLauncher = mEntryActivityResultLauncher
                                            )
                                            // Do not reload group here
                                        },
                                        searchAction = {
                                            // Nothing here, a search is simply performed
                                        },
                                        selectionAction = { _, typeMode, searchInfo ->
                                            if (!entry.isOriginSignatureMatching(searchInfo?.appOrigin)) {
                                                toastError(AppOriginSignatureMismatchException())
                                            } else {
                                                when (typeMode) {
                                                    TypeMode.DEFAULT -> {}
                                                    TypeMode.MAGIKEYBOARD -> {
                                                        if (!database.isReadOnly
                                                            && entry.allowedToSaveSearchInfo(searchInfo)
                                                            && PreferencesUtil.isKeyboardSaveSearchInfoEnable(
                                                                this@GroupActivity
                                                            )
                                                        ) {
                                                            updateEntryWithRegisterInfo(
                                                                database = database,
                                                                entry = entry,
                                                                registerInfo = searchInfo!!.toRegisterInfo()
                                                            )
                                                        } else {
                                                            entrySelectedForSelection(entry)
                                                        }
                                                    }

                                                    TypeMode.AUTOFILL -> {
                                                        if (!database.isReadOnly
                                                            && entry.allowedToSaveSearchInfo(searchInfo)
                                                            && PreferencesUtil.isAutofillSaveSearchInfoEnable(
                                                                this@GroupActivity
                                                            )
                                                        ) {
                                                            updateEntryWithRegisterInfo(
                                                                database = database,
                                                                entry = entry,
                                                                registerInfo = searchInfo!!.toRegisterInfo()
                                                            )
                                                        } else {
                                                            entrySelectedForSelection(entry)
                                                        }
                                                    }

                                                    TypeMode.PASSWORD -> {
                                                        entrySelectedForPasswordSelection(entry)
                                                    }

                                                    TypeMode.PASSKEY -> {
                                                        entrySelectedForPasskeySelection(entry)
                                                    }
                                                }
                                                loadGroup()
                                            }
                                        },
                                        registrationAction = { intentSenderMode, typeMode, registerInfo ->
                                            if (!database.isReadOnly) {
                                                entrySelectedForRegistration(
                                                    database = database,
                                                    entry = entry,
                                                    registerInfo = registerInfo,
                                                    typeMode = typeMode,
                                                    activityResultLauncher = if (intentSenderMode)
                                                        mCredentialActivityResultLauncher else null
                                                )
                                                loadGroup()
                                            } else
                                                finish()
                                        }
                                    )
                                }
                            }
                            is GroupViewModel.GroupEvent.EditGroup -> {
                                launchDialogForGroupUpdate(event.group)
                            }
                            is GroupViewModel.GroupEvent.EditEntry -> {
                                mDatabase?.let { database ->
                                    val entryId = event.entry.nodeId
                                    if (mDatabaseAllowUserVerification) {
                                        checkUserVerification(
                                            userVerificationViewModel = mUserVerificationViewModel,
                                            dataToVerify = UserVerificationData(
                                                actionType = UserVerificationActionType.EDIT_ENTRY,
                                                database = database,
                                                entryId = entryId
                                            )
                                        )
                                    } else {
                                        editEntry(database, entryId)
                                    }
                                }
                            }
                            is GroupViewModel.GroupEvent.ShowGroup -> {
                                launchDialogToShowGroupInfo(event.group)
                            }
                            is GroupViewModel.GroupEvent.CopyNodes -> {
                                loadGroup(clearSearch = true)
                            }
                            is GroupViewModel.GroupEvent.MoveNodes -> {
                                loadGroup(clearSearch = true)
                            }
                            is GroupViewModel.GroupEvent.DeleteNodes -> {
                                deleteNodes(event.deleteActionState.nodes, event.deleteActionState.isRecycleBin)
                            }
                            is GroupViewModel.GroupEvent.PasteNodes -> {
                                when (event.pasteActionState.pasteMode) {
                                    NodeActionMode.PASTE_FROM_COPY -> {
                                        copyNodes(
                                            newParentId = event.pasteActionState.parentId,
                                            nodesToCopy = event.pasteActionState.nodes
                                        )
                                    }
                                    NodeActionMode.PASTE_FROM_MOVE -> {
                                        moveNodes(
                                            newParentId = event.pasteActionState.parentId,
                                            nodesToMove = event.pasteActionState.nodes
                                        )
                                    }
                                    else -> {}
                                }
                            }
                            is GroupViewModel.GroupEvent.ScrollTo -> {
                                addNodeButtonView?.hideOrShowButtonOnScrollListener(event.dy)
                            }
                            is GroupViewModel.GroupEvent.HideKeyboard -> {
                                hideKeyboard()
                            }
                            is GroupViewModel.GroupEvent.ClearSearch -> {
                                hideKeyboard()
                                intent.removeAutoSearch()
                                if (Intent.ACTION_SEARCH == intent.action) {
                                    intent.action = Intent.ACTION_DEFAULT
                                    intent.removeExtra(SearchManager.QUERY)
                                }
                            }
                            else -> {}
                        }
                    }
                }
                launch {
                    mSearchViewModel.searchActivated.collect { state ->
                        showSearch(state)
                    }
                }
                launch {
                    mGroupViewModel.nodeActionState.collect { state ->
                        if (state.isActive) {
                            if (activeActionMode == null) {
                                activeActionMode = toolbarAction?.startSupportActionMode(actionModeCallback)
                            }
                            activeActionMode?.invalidate()
                        } else {
                            activeActionMode?.finish()
                        }
                    }
                }
                launch {
                    mGroupEditViewModel.nodeEditEvents.collect { event ->
                        when (event) {
                            is NodeEditViewModel.NodeEditEvent.RequestIconSelection -> {
                                IconPickerActivity.launch(
                                    context = this@GroupActivity,
                                    previousIcon = event.icon,
                                    resultLauncher = mIconSelectionActivityResultLauncher
                                )
                            }
                            is NodeEditViewModel.NodeEditEvent.OnBackgroundColorSelected -> {
                                // TODO Group background color
                            }
                            is NodeEditViewModel.NodeEditEvent.OnForegroundColorSelected -> {
                                // TODO Group foreground color
                            }
                            is NodeEditViewModel.NodeEditEvent.RequestDateTimeSelection -> {
                                if (event.dateInstant.type == DateInstant.Type.TIME) {
                                    // Launch the time picker
                                    Builder().build().apply {
                                        addOnPositiveButtonClickListener {
                                            mGroupEditViewModel.selectTime(DataTime(this.hour, this.minute))
                                        }
                                        show(supportFragmentManager, "TimePickerFragment")
                                    }
                                } else {
                                    // Launch the date picker
                                    MaterialDatePicker.Builder.datePicker().build().apply {
                                        addOnPositiveButtonClickListener {
                                            mGroupEditViewModel.selectDate(datePickerToDataDate(it))
                                        }
                                        show(supportFragmentManager, "DatePickerFragment")
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                }
                launch {
                    mMainCredentialDialogViewModel.mainCredentialEvent.collect { credentialState ->
                        when (credentialState) {
                            is MainCredentialDialogViewModel.MainCredentialEvent.OnMainCredentialEntered -> {
                                mergeDatabaseFrom(credentialState.databaseUri, credentialState.mainCredential)
                            }
                            is MainCredentialDialogViewModel.MainCredentialEvent.OnMainCredentialCanceled -> {}
                        }
                    }
                }
                launch {
                    mGroupEditViewModel.onCreateGroup.collect { groupInfo ->
                        mGroupViewModel.mainGroup?.nodeId?.let { parentId ->
                            createGroup(parentId, groupInfo)
                        }
                    }
                }
                launch {
                    mGroupEditViewModel.onUpdateGroup.collect { groupInfo ->
                        updateGroup(groupInfo)
                    }
                }
                launch {
                    mUserVerificationViewModel.onUserVerificationCanceled.collect { result ->
                        coordinatorError?.showError(result.error)
                    }
                }
                launch {
                    mUserVerificationViewModel.onUserVerificationSucceeded.collect { data ->
                        when (data.actionType) {
                            UserVerificationActionType.EDIT_ENTRY -> {
                                editEntry(data.database, data.entryId)
                            }
                            UserVerificationActionType.MERGE_FROM_DATABASE -> {
                                openFile(openDatabaseToMergeFileResultLauncher)
                            }
                            UserVerificationActionType.SAVE_DATABASE_COPY_TO -> {
                                createDatabaseBackupFile()
                            }
                            else -> {}
                        }
                    }
                }
            }
        }

        // Add listeners to the add buttons
        addNodeButtonView?.setAddGroupClickListener {
            launchDialogForGroupCreation()
        }
        addNodeButtonView?.setAddEntryClickListener {
            mDatabase?.let { database ->
                mGroupViewModel.mainGroup?.nodeId?.let { currentGroupId ->
                    EntrySelectionHelper.doSpecialAction(
                        activity = this@GroupActivity,
                        defaultAction = {
                            EntryEditActivity.launch(
                                activity = this@GroupActivity,
                                database = database,
                                registrationType = EntryEditActivity.RegistrationType.CREATE,
                                nodeId = currentGroupId,
                                activityResultLauncher = mEntryActivityResultLauncher
                            )
                        },
                        searchAction = {
                            // Search not used
                        },
                        selectionAction = { intentSenderMode, typeMode, searchInfo ->
                            EntryEditActivity.launchForSelection(
                                context = this@GroupActivity,
                                database = database,
                                typeMode = typeMode,
                                groupId = currentGroupId,
                                searchInfo = searchInfo,
                                activityResultLauncher = if (intentSenderMode)
                                    mCredentialActivityResultLauncher else null
                            )
                            onLaunchActivitySpecialMode()
                        },
                        registrationAction = { intentSenderMode, typeMode, registerInfo ->
                            EntryEditActivity.launchForRegistration(
                                context = this@GroupActivity,
                                database = database,
                                nodeId = currentGroupId,
                                registerInfo = registerInfo,
                                typeMode = typeMode,
                                registrationType = EntryEditActivity.RegistrationType.CREATE,
                                activityResultLauncher = if (intentSenderMode)
                                    mCredentialActivityResultLauncher else null
                            )
                            onLaunchActivitySpecialMode()
                        }
                    )
                }
            }
        }
    }

    private fun createDatabaseBackupFile() {
        createDatabaseFile(
            createDatabaseBackupFileResultLauncher,
            addCurrentDateToName = true,
            extension = mDatabase?.defaultFileExtension
        )
    }

    override fun viewToInvalidateTimeout(): View? = drawerLayout

    private fun loadGroup(clearSearch: Boolean = false) {
        if (clearSearch)
            mSearchViewModel.deactivateSearch()
        mGroupViewModel.loadGroup()
    }

    override fun onDatabaseRetrieved(database: ContextualDatabase) {
        super.onDatabaseRetrieved(database)

        mGroupViewModel.onDatabaseLoaded(database)
        updateQuackHeader()

        mBreadcrumbAdapter?.apply {
            // Open group on breadcrumb click
            onItemClickListener = { group ->
                mGroupViewModel.onBreadcrumbClicked(group)
            }
            onLongItemClickListener = { group ->
                mGroupViewModel.onBreadcrumbLongClicked(group)
            }
        }
        breadcrumbListView?.apply {
            adapter = mBreadcrumbAdapter
        }

        mGroupEditViewModel.groupNamesNotAllowed = database.groupNamesNotAllowed

        loadGroup()

        // Update view
        mBreadcrumbAdapter?.iconDrawableFactory = database.iconDrawableFactory
        invalidateOptionsMenu()
    }

    override fun onDatabaseActionFinished(
        database: ContextualDatabase,
        actionTask: String,
        result: ActionRunnable.Result
    ) {
        super.onDatabaseActionFinished(database, actionTask, result)
        if (!mOrganizing && !mCsvImporting) updateQuackHeader()
        if (mCsvImporting && (actionTask == DatabaseTaskNotificationService.ACTION_DATABASE_CREATE_ENTRY_TASK
                    || actionTask == DatabaseTaskNotificationService.ACTION_DATABASE_CREATE_GROUP_TASK)) {
            if (result.isSuccess) {
                if (actionTask == DatabaseTaskNotificationService.ACTION_DATABASE_CREATE_ENTRY_TASK) mCsvCount++
                importNext()
            } else {
                mCsvImporting = false
            }
        } else if (mOrganizing && (actionTask == DatabaseTaskNotificationService.ACTION_DATABASE_CREATE_GROUP_TASK
                    || actionTask == ACTION_DATABASE_MOVE_NODES_TASK)) {
            if (result.isSuccess) organizeNext() else mOrganizing = false
        }
        when (actionTask) {
            ACTION_DATABASE_UPDATE_ENTRY_TASK -> {
                if (result.isSuccess) {
                    EntrySelectionHelper.doSpecialAction(
                        activity = this,
                        defaultAction = {
                            // Standard not used after task
                        },
                        searchAction = {
                            // Search not used
                        },
                        selectionAction = { _, typeMode, _ ->
                            try {
                                result.data?.getNewEntry(database)?.let { entry ->
                                    when (typeMode) {
                                        TypeMode.DEFAULT -> {}
                                        TypeMode.MAGIKEYBOARD ->
                                            entrySelectedForSelection(entry)
                                        TypeMode.AUTOFILL ->
                                            entrySelectedForSelection(entry)
                                        TypeMode.PASSKEY ->
                                            entrySelectedForPasskeySelection(entry)
                                        TypeMode.PASSWORD ->
                                            entrySelectedForPasswordSelection(entry)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Unable to retrieve entry action for selection", e)
                            }
                        },
                        registrationAction = { _, _, _ ->
                            // Save not used
                        }
                    )
                }
            }
        }
        if (actionTask != ACTION_DATABASE_TOUCH_GROUP_TASK
            && actionTask != ACTION_DATABASE_TOUCH_ENTRY_TASK) {
            // Too many special cases to make specific additions or deletions,
            // rebuilt the list works well.
            loadGroup()
        }
        if (actionTask == ACTION_DATABASE_UPDATE_GROUP_TASK
            || actionTask == ACTION_DATABASE_UPDATE_ENTRY_TASK
            || actionTask == ACTION_DATABASE_MOVE_NODES_TASK
            || actionTask == ACTION_DATABASE_COPY_NODES_TASK) {
            finishNodeAction()
        }
    }

    private fun showSearch(show: Boolean = true) {
        val searchFragment =
            supportFragmentManager.findFragmentByTag(SEARCH_FRAGMENT_TAGE) as? SearchFragment
                ?: SearchFragment()
        // Attach fragment to content view
        supportFragmentManager.beginTransaction().apply {
            setCustomAnimations(
                R.anim.slide_in_bottom,
                R.anim.slide_out_bottom,
                R.anim.slide_in_bottom,
                R.anim.slide_out_bottom
            )
            if (!searchFragment.isAdded && show) {
                add(
                    R.id.search_content_view,
                    searchFragment,
                    SEARCH_FRAGMENT_TAGE
                )
            } else if (searchFragment.isAdded && !show) {
                remove(searchFragment)
            }
        }.commit()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        Log.d(TAG, "setNewIntent: $intent")
        setIntent(intent)
        manageIntent(intent)
    }

    private fun manageIntent(intent: Intent?) {
        intent?.let {
            // Info search
            val searchInfo = if (it.retrieveAutoSearch()) it.retrieveSearchInfo() else null
            // External search
            val searchQuery = if (Intent.ACTION_SEARCH == it.action)
                it.getStringExtra(SearchManager.QUERY) else null
            mSearchViewModel.processSearchData(searchInfo, searchQuery)
            it.action = Intent.ACTION_DEFAULT
            it.removeExtra(SearchManager.QUERY)
        }
    }

    private fun entrySelectedForSelection(entry: EntryInfo) {
        mSearchViewModel.clearSearch()
        // Build response with the entry selected
        this.buildSpecialModeResponseAndSetResult(entry)
        onValidateSpecialMode()
    }

    private fun entrySelectedForPasswordSelection(entry: EntryInfo) {
        mSearchViewModel.clearSearch()
        // Build response with the entry selected
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            buildPasswordResponseAndSetResult(entryInfo = entry)
        }
        onValidateSpecialMode()
    }

    private fun entrySelectedForPasskeySelection(entry: EntryInfo) {
        mSearchViewModel.clearSearch()
        // Build response with the entry selected
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            buildPasskeyResponseAndSetResult(entryInfo = entry)
        }
        onValidateSpecialMode()
    }

    private fun entrySelectedForRegistration(
        database: ContextualDatabase,
        entry: EntryInfo,
        activityResultLauncher: ActivityResultLauncher<Intent>?,
        registerInfo: RegisterInfo?,
        typeMode: TypeMode
    ) {
        mSearchViewModel.clearSearch()
        // Registration to update the entry
        EntryEditActivity.launchForRegistration(
            context = this@GroupActivity,
            database = database,
            activityResultLauncher = activityResultLauncher,
            nodeId = entry.nodeId,
            registerInfo = registerInfo,
            typeMode = typeMode,
            registrationType = EntryEditActivity.RegistrationType.UPDATE
        )
        onLaunchActivitySpecialMode()
    }

    private fun updateEntryWithRegisterInfo(
        database: ContextualDatabase,
        entry: EntryInfo,
        registerInfo: RegisterInfo
    ) {
        database.saveRegisterInfoIn(entry, registerInfo)
        updateEntry(entry)
    }

    private fun editEntry(database: ContextualDatabase?, entryId: EntryId?) {
        database?.let {
            entryId?.let {
                EntryEditActivity.launch(
                    activity = this@GroupActivity,
                    database = database,
                    registrationType = EntryEditActivity.RegistrationType.UPDATE,
                    nodeId = entryId,
                    activityResultLauncher = mEntryActivityResultLauncher
                )
            }
        }
    }

    private fun finishNodeAction() {
        mGroupViewModel.finishNodeAction()
    }

    private fun launchDialogToShowGroupInfo(group: GroupInfo) {
        GroupDialogFragment.launch(group)
            .show(supportFragmentManager, GroupDialogFragment.TAG_SHOW_GROUP)
    }

    private fun launchDialogForGroupCreation() {
        GroupEditDialogFragment.create(GroupInfo().apply {
            // Init notes if available
            if (mDatabase?.allowAddNoteInEachGroup == true) { notes = "" }
        }).show(supportFragmentManager, GroupEditDialogFragment.TAG_CREATE_GROUP)
    }

    private fun launchDialogForGroupUpdate(group: GroupInfo) {
        GroupEditDialogFragment.update(group)
            .show(supportFragmentManager, GroupEditDialogFragment.TAG_CREATE_GROUP)
    }

    private fun launchDialogToAskMainCredential(uri: Uri?) {
        MainCredentialDialogFragment.getInstance(uri)
            .show(supportFragmentManager, MainCredentialDialogFragment.TAG_ASK_MAIN_CREDENTIAL)
    }

    override fun onResume() {
        super.onResume()

        // Show the lock button
        lockView?.visibility = if (PreferencesUtil.showLockDatabaseButton(this)) {
            View.VISIBLE
        } else {
            View.GONE
        }
        // Padding if lock button visible
        toolbarAction?.updateButtonPaddingStart()

        loadGroup()
    }

    private fun prepareDatabaseNavMenu() {
        // hide or show nav menu
        databaseNavView?.apply {
            //  depending on current mode
            val modeCondition = mSpecialMode == SpecialMode.DEFAULT
            menu.findItem(R.id.menu_app_settings)?.isVisible = modeCondition
            menu.findItem(R.id.menu_merge_from)?.isVisible = mGroupViewModel.mergeFromDatabaseActionAllowed() && modeCondition
            menu.findItem(R.id.menu_save_copy_to)?.isVisible = mGroupViewModel.copyToDatabaseActionAllowed() && modeCondition
            menu.findItem(R.id.menu_about)?.isVisible = modeCondition
            menu.findItem(R.id.menu_contribute)?.apply {
                title = getString(if (BuildConfig.CLOSED_STORE) R.string.get_keepro else R.string.contribute)
                isVisible = !context.isContributingUser() && modeCondition
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        super.onCreateOptionsMenu(menu)

        if (mGroupViewModel.databaseActionsAllowed()) {
            val inflater = menuInflater
            inflater.inflate(R.menu.search, menu)
            inflater.inflate(R.menu.tree, menu)
            inflater.inflate(R.menu.database, menu)
            if (!mGroupViewModel.saveDatabaseActionAllowed()) {
                menu.findItem(R.id.menu_save_database)?.isVisible = false
            }
            if (!mGroupViewModel.mergeDatabaseActionAllowed()
                || mSpecialMode != SpecialMode.DEFAULT
            ) {
                menu.findItem(R.id.menu_merge_database)?.isVisible = false
            }
            if (!mGroupViewModel.reloadDatabaseActionAllowed()
                || mSpecialMode != SpecialMode.DEFAULT
            ) {
                menu.findItem(R.id.menu_reload_database)?.isVisible = false
            }
            // Menu for recycle bin
            if (mGroupViewModel.recycleBinActionsAllowed()) {
                inflater.inflate(R.menu.recycle_bin, menu)
            }

            prepareDatabaseNavMenu()

            // Launch education screen
            launchEducationalHints {
                performedNextEducation(menu)
            }
        }

        return true
    }

    private fun performedNextEducation(menu: Menu) {

        // If no node, show education to add new one
        val addNodeButtonEducationPerformed = !mGroupViewModel.actionNodeInProgress()
                && addNodeButtonView?.addButtonView != null
                && addNodeButtonView!!.isEnable
                && mGroupActivityEducation.checkAndPerformedAddNodeButtonEducation(
            addNodeButtonView?.addButtonView!!,
            {
                addNodeButtonView?.openButtonIfClose()
            },
            {
                performedNextEducation(menu)
            }
        )
        if (!addNodeButtonEducationPerformed) {

            val searchMenuEducationPerformed = toolbar != null
                    && toolbar!!.findViewById<View>(R.id.menu_search) != null
                    && mGroupActivityEducation.checkAndPerformedSearchMenuEducation(
                toolbar!!.findViewById(R.id.menu_search),
                {
                    menu.findItem(R.id.menu_search).expandActionView()
                },
                {
                    performedNextEducation(menu)
                })

            if (!searchMenuEducationPerformed) {

                val sortMenuEducationPerformed = toolbar != null
                        && toolbar!!.findViewById<View>(R.id.menu_sort) != null
                        && mGroupActivityEducation.checkAndPerformedSortMenuEducation(
                    toolbar!!.findViewById(R.id.menu_sort),
                    {
                        onOptionsItemSelected(menu.findItem(R.id.menu_sort))
                    },
                    {
                        performedNextEducation(menu)
                    })

                if (!sortMenuEducationPerformed) {
                    // lockMenuEducationPerformed
                    val lockButtonView = findViewById<View>(R.id.lock_button)
                    lockButtonView != null
                            && mGroupActivityEducation.checkAndPerformedLockMenuEducation(
                        lockButtonView,
                        {
                            lockAndExit()
                        },
                        {
                            performedNextEducation(menu)
                        })
                }
            }
        }
    }

    override fun hideHomeButtonIfModeIsNotDefault(): Boolean {
        return false
    }

    private fun requestSort() {
        SortDialogFragment.getInstance()
            .show(supportFragmentManager, "sortDialog")
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                drawerLayout?.openDrawer(GravityCompat.START)
                return true
            }
            R.id.menu_search -> {
                mSearchViewModel.activateSearch()
                return true
            }
            R.id.menu_sort -> {
                requestSort()
                return true
            }
            R.id.menu_save_database -> {
                saveDatabase()
                return true
            }
            R.id.menu_merge_database -> {
                mergeDatabase()
                return true
            }
            R.id.menu_reload_database -> {
                reloadDatabase()
                return true
            }
            R.id.menu_empty_recycle_bin -> {
                mGroupViewModel.emptyRecycleBin()
                return true
            }
            else -> {
                return super.onOptionsItemSelected(item)
            }
        }
    }

    override fun onCancelSpecialMode() {
        super.onCancelSpecialMode()
        loadGroup(clearSearch = true)
    }

    override fun startActivity(intent: Intent) {
        // Get the intent, verify the action and get the query
        if (Intent.ACTION_SEARCH == intent.action) {
            // manually launch the same search activity
            val searchIntent = getIntent().apply {
                // add query to the Intent Extras
                action = Intent.ACTION_SEARCH
                putExtra(SearchManager.QUERY, intent.getStringExtra(SearchManager.QUERY))
            }
            setIntent(searchIntent)
            onNewIntent(searchIntent)
        } else {
            super.startActivity(intent)
        }
    }

    override fun onDatabaseBackPressed() {
        // Normal way when we are not in root
        when {
            Intent.ACTION_SEARCH == intent.action -> {
                // Load the main group after remove search
                loadGroup(clearSearch = true)
            }
            mSearchViewModel.isSearchActivated -> {
                mSearchViewModel.deactivateSearch()
            }
            mGroupViewModel.nodeActionState.value.nodeActionMode != null -> {
                // After isSearchActivated to permit search close
                finishNodeAction()
            }
            mGroupViewModel.previousGroupExists() -> {
                // Load the previous group
                mGroupViewModel.loadPreviousGroup()
            }
            mGroupViewModel.isCurrentGroupIsRoot -> {
                // In root, lock if needed
                mSearchViewModel.clearSearch()
                intent.removeModes()
                intent.removeInfo()
                if (PreferencesUtil.isLockDatabaseWhenBackButtonOnRootClicked(this)) {
                    lockAndExit()
                } else {
                    backToTheAppCaller()
                }
            }
            else -> {
                super.onRegularBackPressed()
            }
        }
    }

    companion object {
        private const val CSV_GROUP = "Importadas"


        private val TAG = GroupActivity::class.java.name

        private const val GROUP_FRAGMENT_TAG = "GROUP_FRAGMENT_TAG"
        private const val SEARCH_FRAGMENT_TAGE = "SEARCH_FRAGMENT_TAGE"
        private const val AUTO_SEARCH_KEY = "AUTO_SEARCH_KEY"

        fun Intent.retrieveAutoSearch(): Boolean {
            return this.getBooleanExtra(AUTO_SEARCH_KEY, false)
        }

        fun Intent.addAutoSearch(autoSearch: Boolean) {
            this.putExtra(AUTO_SEARCH_KEY, autoSearch)
        }

        fun Intent.removeAutoSearch() {
            this.removeExtra(AUTO_SEARCH_KEY)
        }

        private fun buildIntent(
            context: Context,
            intentBuildLauncher: (Intent) -> Unit
        ) {
            intentBuildLauncher.invoke(
                Intent(context, GroupActivity::class.java)
            )
        }

        private fun checkTimeAndBuildIntent(
            context: Context,
            intentBuildLauncher: (Intent) -> Unit
        ) {
            if (TimeoutHelper.checkTimeAndLockIfTimeout(context)) {
                buildIntent(context, intentBuildLauncher)
            }
        }

        /*
         * -------------------------
         * 		Standard Launch
         * -------------------------
         */
        fun launch(
            context: Context,
            database: ContextualDatabase,
            autoSearch: Boolean = false
        ) {
            if (database.loaded) {
                checkTimeAndBuildIntent(context) { intent ->
                    intent.addAutoSearch(autoSearch)
                    context.startActivity(intent)
                }
            }
        }

        /*
         * -------------------------
         * 		Search Launch
         * -------------------------
         */
        fun launchForSearch(
            context: Context,
            database: ContextualDatabase,
            searchInfo: SearchInfo,
            autoSearch: Boolean = false
        ) {
            if (database.loaded) {
                checkTimeAndBuildIntent(context) { intent ->
                    intent.addAutoSearch(autoSearch)
                    intent.addSearchInfo(searchInfo)
                    context.startActivity(intent)
                }
            }
        }

        /*
         * -------------------------
         * 		Selection Launch
         * -------------------------
         */
        fun launchForSelection(
            context: Context,
            database: ContextualDatabase,
            typeMode: TypeMode,
            searchInfo: SearchInfo? = null,
            autoSearch: Boolean = false,
            activityResultLauncher: ActivityResultLauncher<Intent>?,
        ) {
            if (database.loaded) {
                checkTimeAndBuildIntent(context) { intent ->
                    intent.addAutoSearch(autoSearch)
                    EntrySelectionHelper.startActivityForSelectionModeResult(
                        context = context,
                        intent = intent,
                        typeMode = typeMode,
                        searchInfo = searchInfo,
                        activityResultLauncher = activityResultLauncher
                    )
                }
            }
        }

        /*
         * -------------------------
         * 		Registration Launch
         * -------------------------
         */
        fun launchForRegistration(
            context: Context,
            database: ContextualDatabase,
            typeMode: TypeMode,
            registerInfo: RegisterInfo? = null,
            activityResultLauncher: ActivityResultLauncher<Intent>?,
        ) {
            if (database.loaded && !database.isReadOnly) {
                checkTimeAndBuildIntent(context) { intent ->
                    intent.putExtra(AUTO_SEARCH_KEY, false)
                    EntrySelectionHelper.startActivityForRegistrationModeResult(
                        context,
                        activityResultLauncher,
                        intent,
                        registerInfo,
                        typeMode
                    )
                }
            }
        }

        /*
         * -------------------------
         * 		Global Launch
         * -------------------------
         */
        fun launch(
            activity: Activity,
            database: ContextualDatabase,
            onValidateSpecialMode: () -> Unit,
            onCancelSpecialMode: () -> Unit,
            onLaunchActivitySpecialMode: () -> Unit,
            activityResultLauncher: ActivityResultLauncher<Intent>?
        ) {
            EntrySelectionHelper.doSpecialAction(
                activity = activity,
                defaultAction = {
                    // Default action
                    launch(
                        activity,
                        database,
                        true
                    )
                },
                searchAction = { searchInfo ->
                    // Search action
                    if (database.loaded) {
                        launchForSearch(activity,
                            database,
                            searchInfo,
                            true)
                        onLaunchActivitySpecialMode()
                    } else {
                        // Simply close if database not opened
                        onCancelSpecialMode()
                    }
                },
                selectionAction = { intentSenderMode, typeMode, searchInfo ->
                    SearchHelper.checkAutoSearchInfo(
                        context = activity,
                        database = database,
                        searchInfo = searchInfo,
                        onItemsFound = { _, items ->
                            when (typeMode) {
                                TypeMode.DEFAULT -> {}
                                TypeMode.MAGIKEYBOARD -> {
                                    activity.buildSpecialModeResponseAndSetResult(items)
                                    onValidateSpecialMode()
                                }
                                TypeMode.AUTOFILL -> {
                                    // Response is build
                                    activity.buildSpecialModeResponseAndSetResult(items)
                                    onValidateSpecialMode()
                                }
                                TypeMode.PASSWORD -> {
                                    EntrySelectionHelper.performSelection(
                                        items = items,
                                        actionPopulateCredentialProvider = { entryInfo ->
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                                activity.buildPasswordResponseAndSetResult(entryInfo)
                                            }
                                            onValidateSpecialMode()
                                        },
                                        actionEntrySelection = {
                                            launchForSelection(
                                                context = activity,
                                                database = database,
                                                typeMode = TypeMode.PASSWORD,
                                                searchInfo = searchInfo,
                                                activityResultLauncher = activityResultLauncher,
                                                autoSearch = true
                                            )
                                            onLaunchActivitySpecialMode()
                                        }
                                    )
                                }
                                TypeMode.PASSKEY -> {
                                    // Response is build
                                    EntrySelectionHelper.performSelection(
                                        items = items,
                                        actionPopulateCredentialProvider = { entryInfo ->
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                                activity.buildPasskeyResponseAndSetResult(entryInfo)
                                            }
                                            onValidateSpecialMode()
                                        },
                                        actionEntrySelection = {
                                            launchForSelection(
                                                context = activity,
                                                database = database,
                                                typeMode = TypeMode.PASSKEY,
                                                searchInfo = searchInfo,
                                                activityResultLauncher = activityResultLauncher,
                                                autoSearch = true
                                            )
                                            onLaunchActivitySpecialMode()
                                        }
                                    )
                                }
                            }
                        },
                        onItemNotFound = {
                            // Here no search info found, disable auto search
                            launchForSelection(
                                context = activity,
                                database = database,
                                typeMode = typeMode,
                                searchInfo = searchInfo,
                                autoSearch = false,
                                activityResultLauncher = if (intentSenderMode)
                                    activityResultLauncher else null
                            )
                            onLaunchActivitySpecialMode()
                        },
                        onDatabaseClosed = {
                            // Simply close if database not opened, normally not happened
                            onCancelSpecialMode()
                        }
                    )
                },
                registrationAction = { intentSenderMode, typeMode, registerInfo ->
                    // Save info
                    if (database.loaded) {
                        if (!database.isReadOnly) {
                            launchForRegistration(
                                context = activity,
                                database = database,
                                registerInfo = registerInfo,
                                typeMode = typeMode,
                                activityResultLauncher = if (intentSenderMode)
                                    activityResultLauncher else null
                            )
                            onLaunchActivitySpecialMode()
                        } else {
                            activity.toastError(RegisterInReadOnlyDatabaseException())
                            onCancelSpecialMode()
                        }
                    } else {
                        onCancelSpecialMode()
                    }
                }
            )
        }
    }
}
