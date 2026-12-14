package com.kunzisoft.keepass.utils

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.PasswordTransformationMethod
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDialog
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.kunzisoft.keepass.R
import com.kunzisoft.keepass.database.element.Database
import com.kunzisoft.keepass.database.element.Entry
import com.kunzisoft.keepass.view.QuackRingView

/**
 * QuackGuard: telas Saude, Categorias e Adicionar senha no visual do design
 * (fundo escuro, cartoes, anel de nota, amarelo de destaque). Tudo offline.
 */
object QuackScreens {

    // ---------------------------------------------------------------- base

    private class Ui(val context: Context) {
        private val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun color(id: Int) = ContextCompat.getColor(context, id)

        val bg get() = color(R.color.qg_bg)
        val surface get() = color(R.color.qg_surface)
        val surfaceHigh get() = color(R.color.qg_surface_high)
        val outline get() = color(R.color.qg_outline)
        val text get() = color(R.color.qg_text)
        val muted get() = color(R.color.qg_text_muted)
        val faint get() = color(R.color.qg_text_faint)
        val accent get() = color(R.color.qg_accent)
        val onAccent get() = color(R.color.qg_on_accent)
        val good get() = color(R.color.qg_good)
        val warn get() = color(R.color.qg_warn)
        val bad get() = color(R.color.qg_bad)

        fun shape(fill: Int, radius: Int, stroke: Int? = null, strokeDp: Int = 1) =
            GradientDrawable().apply {
                setColor(fill)
                cornerRadius = dp(radius).toFloat()
                if (stroke != null) setStroke(dp(strokeDp), stroke)
            }

        fun card() = shape(surface, 16, outline)

        fun text(
            value: CharSequence,
            sizeSp: Float,
            color: Int = text,
            bold: Boolean = false
        ) = TextView(context).apply {
            this.text = value
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

        fun caption(value: String) = text(value.uppercase(), 12f, faint, bold = true).apply {
            letterSpacing = 0.08f
            setPadding(dp(4), dp(20), 0, dp(8))
        }

        fun icon(resId: Int, tint: Int, sizeDp: Int) = ImageView(context).apply {
            setImageResource(resId)
            ImageViewCompat.setImageTintList(this, android.content.res.ColorStateList.valueOf(tint))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

        fun lp(
            width: Int = ViewGroup.LayoutParams.MATCH_PARENT,
            height: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
            weight: Float = 0f,
            top: Int = 0,
            end: Int = 0
        ) = LinearLayout.LayoutParams(width, height, weight).apply {
            topMargin = dp(top)
            marginEnd = dp(end)
        }

        fun row() = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun column() = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        /** Botao principal amarelo ou secundario contornado, com 48dp de altura minima. */
        fun button(label: String, primary: Boolean, iconRes: Int? = null) = row().apply {
            gravity = Gravity.CENTER
            minimumHeight = dp(52)
            background = if (primary) shape(accent, 14) else shape(surface, 14, outline)
            isClickable = true
            isFocusable = true
            contentDescription = label
            val color = if (primary) onAccent else text
            if (iconRes != null) addView(icon(iconRes, color, 18).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(8)
            })
            addView(text(label, 15f, color, bold = true))
        }

        /** Area de toque com 48dp e o rotulo escrito no proprio texto. */
        fun linkAction(label: String, color: Int) = text(label, 14f, color, bold = true).apply {
            minHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(4), 0)
            isClickable = true
            isFocusable = true
        }
    }

    /** Tela cheia com fundo do design, botao voltar e conteudo rolavel. */
    private fun page(
        activity: Activity,
        title: String,
        subtitle: String?,
        build: (ui: Ui, content: LinearLayout, close: () -> Unit) -> Unit
    ): AppCompatDialog {
        val ui = Ui(activity)
        val dialog = AppCompatDialog(
            activity,
            com.google.android.material.R.style.Theme_Material3_Dark_NoActionBar
        )
        val content = ui.column().apply {
            setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(32))
        }
        val back = ImageView(activity).apply {
            setImageResource(R.drawable.ic_qg_back)
            ImageViewCompat.setImageTintList(
                this, android.content.res.ColorStateList.valueOf(ui.text)
            )
            background = ui.shape(ui.surface, 12, ui.outline)
            setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10))
            contentDescription = "Voltar"
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))
            setOnClickListener { dialog.dismiss() }
        }
        content.addView(back)
        content.addView(ui.text(title, 30f, ui.text, bold = true).apply {
            layoutParams = ui.lp(top = 16)
        })
        if (subtitle != null) {
            content.addView(ui.text(subtitle, 14f, ui.muted).apply {
                layoutParams = ui.lp(top = 4)
            })
        }
        build(ui, content) { dialog.dismiss() }

        val scroll = ScrollView(activity).apply {
            setBackgroundColor(ui.bg)
            isFillViewport = true
            addView(content)
        }
        dialog.setContentView(scroll)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(ui.bg))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        dialog.show()
        return dialog
    }

    // ---------------------------------------------------------------- Saude

    fun levelName(level: Int) = when (level) {
        1 -> "Filhote"
        2 -> "Guarda Novato"
        3 -> "Guarda Júnior"
        4 -> "Guarda Pleno"
        else -> "Guarda Sênior"
    }

    fun scoreLabel(score: Int) = when {
        score >= 90 -> "Ótimo"
        score >= 70 -> "Bom"
        score >= 40 -> "Atenção"
        else -> "Crítico"
    }

    fun showHealth(
        activity: Activity,
        report: PasswordHealth.Report,
        points: Int,
        onOpenEntry: (Entry) -> Unit,
        onOnlineCheck: (() -> Unit)?
    ) {
        page(activity, "Saúde", null) { ui, content, close ->
            val ringColor = when {
                report.score >= 90 -> ui.good
                report.score >= 70 -> ui.accent
                report.score >= 40 -> ui.warn
                else -> ui.bad
            }

            // Nota
            val scoreCard = ui.row().apply {
                background = ui.shape(ui.surface, 20, ui.outline)
                setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18))
                layoutParams = ui.lp(top = 16)
                contentDescription = "Nota ${report.score} de 100, ${scoreLabel(report.score)}"
            }
            val ringBox = FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ui.dp(112), ui.dp(112))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            ringBox.addView(QuackRingView(activity).apply {
                strokeWidthDp = 9f
                progress = report.score
                progressColor = ringColor
            }, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            ringBox.addView(ui.column().apply {
                gravity = Gravity.CENTER
                addView(ui.text("${report.score}", 34f, ui.text, bold = true).apply {
                    gravity = Gravity.CENTER
                })
                addView(ui.text("de 100", 11f, ui.faint).apply { gravity = Gravity.CENTER })
            }, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ))
            scoreCard.addView(ringBox)
            val issues = report.issues.size
            scoreCard.addView(ui.column().apply {
                layoutParams = ui.lp(0, weight = 1f).apply { marginStart = ui.dp(16) }
                addView(ui.text(scoreLabel(report.score), 18f, ui.text, bold = true))
                addView(ui.text(
                    when {
                        report.total == 0 -> "Cofre vazio. Adicione ou importe suas senhas."
                        issues == 0 -> "Nada para corrigir. Bom trabalho."
                        issues == 1 -> "Corrigindo o ponto abaixo você chega a 100."
                        else -> "Corrigindo os $issues pontos abaixo você chega a 100."
                    }, 13f, ui.muted
                ).apply { layoutParams = ui.lp(top = 4) })
            })
            content.addView(scoreCard)

            // Contadores
            val tiles = ui.row().apply { layoutParams = ui.lp(top = 12) }
            fun tile(count: Int, label: String, color: Int, last: Boolean) {
                tiles.addView(ui.column().apply {
                    background = ui.card()
                    setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                    layoutParams = ui.lp(0, weight = 1f, end = if (last) 0 else 8)
                    contentDescription = "$count $label"
                    addView(ui.text("$count", 24f, color, bold = true))
                    addView(ui.text(label, 12f, ui.muted))
                })
            }
            tile(report.weak.size, "Fracas", if (report.weak.isEmpty()) ui.good else ui.warn, false)
            tile(report.repeated.size, if (report.repeated.size == 1) "Repetida" else "Repetidas",
                if (report.repeated.isEmpty()) ui.good else ui.accent, false)
            tile(report.leaked.size, "Vazadas",
                if (report.leaked.isEmpty()) ui.good else ui.bad, true)
            content.addView(tiles)

            // Lista do que corrigir
            content.addView(ui.caption("Precisam de atenção"))
            val list = ui.column().apply { background = ui.card() }
            if (report.issues.isEmpty()) {
                list.addView(ui.row().apply {
                    setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
                    addView(ImageView(activity).apply {
                        setImageResource(R.drawable.duck_guard_ok)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        layoutParams = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40))
                    })
                    addView(ui.text("Tudo certo. Nenhuma senha fraca, repetida ou vazada.",
                        14f, ui.text).apply {
                        layoutParams = ui.lp(0, weight = 1f).apply { marginStart = ui.dp(12) }
                    })
                })
            } else {
                val shown = report.issues.take(30)
                shown.forEachIndexed { index, issue ->
                    val tint = if (issue.kind == PasswordHealth.Kind.LEAKED) ui.bad else ui.warn
                    val row = ui.row().apply {
                        setPadding(ui.dp(14), ui.dp(10), ui.dp(6), ui.dp(10))
                        minimumHeight = ui.dp(64)
                    }
                    row.addView(FrameLayout(activity).apply {
                        background = ui.shape(ColorUtils.withAlpha(tint, 0.14f), 10)
                        layoutParams = LinearLayout.LayoutParams(ui.dp(36), ui.dp(36))
                        addView(ui.icon(R.drawable.ic_qg_warning, tint, 18).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ui.dp(18), ui.dp(18), Gravity.CENTER
                            )
                        })
                    })
                    row.addView(ui.column().apply {
                        layoutParams = ui.lp(0, weight = 1f).apply { marginStart = ui.dp(12) }
                        addView(ui.text(issue.title, 15f, ui.text, bold = true).apply {
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                        })
                        addView(ui.text(issue.detail, 12f, ui.muted))
                    })
                    val action = if (issue.kind == PasswordHealth.Kind.EMPTY) "Abrir" else "Corrigir"
                    row.addView(ui.linkAction(action, ui.accent).apply {
                        contentDescription = "$action ${issue.title}"
                        setOnClickListener {
                            close()
                            onOpenEntry(issue.entry)
                        }
                    })
                    list.addView(row)
                    if (index < shown.size - 1) {
                        list.addView(View(activity).apply {
                            setBackgroundColor(ui.outline)
                            layoutParams = ui.lp(height = 1).apply {
                                marginStart = ui.dp(14); marginEnd = ui.dp(14)
                            }
                        })
                    }
                }
                if (report.issues.size > shown.size) {
                    list.addView(ui.text("E mais ${report.issues.size - shown.size}.", 13f, ui.muted)
                        .apply { setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(14)) })
                }
            }
            content.addView(list)

            // Nivel e pontos
            val level = 1 + points / 100
            content.addView(ui.row().apply {
                background = ui.card()
                setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14))
                layoutParams = ui.lp(top = 12)
                addView(ui.text("Nível $level · ${levelName(level)}", 14f, ui.text, bold = true)
                    .apply { layoutParams = ui.lp(0, weight = 1f) })
                addView(ui.text("$points pts", 14f, ui.accent, bold = true).apply {
                    typeface = Typeface.MONOSPACE
                })
            })
            content.addView(ui.text(
                "Cada senha que você troca por uma única vale 10 pontos.", 12f, ui.faint
            ).apply { layoutParams = ui.lp(top = 8) })

            if (onOnlineCheck != null) {
                content.addView(ui.button("Verificar vazamentos online", false).apply {
                    layoutParams = ui.lp(top = 16)
                    setOnClickListener { onOnlineCheck() }
                })
            }
            content.addView(ui.text(
                "Conferido offline contra as 10 mil senhas mais vazadas.", 12f, ui.faint
            ).apply { layoutParams = ui.lp(top = 12) })
        }
    }

    // ---------------------------------------------------------------- Categorias

    fun showCategories(
        activity: Activity,
        database: Database,
        openEntry: (Entry) -> Unit,
        onOrganize: () -> Unit
    ) {
        val map = QuackGuardTools.categorize(database).filter { it.value.isNotEmpty() }
        if (map.isEmpty()) {
            Toast.makeText(activity, "O cofre ainda está vazio.", Toast.LENGTH_SHORT).show()
            return
        }
        page(activity, "Categorias", "Detectadas automaticamente pelo site de cada senha.") { ui, content, close ->
            val cells = map.entries.sortedByDescending { it.value.size }
            content.addView(View(activity).apply { layoutParams = ui.lp(height = ui.dp(8)) })
            cells.chunked(2).forEach { pair ->
                val line = ui.row().apply { layoutParams = ui.lp(top = 8) }
                pair.forEachIndexed { i, (name, items) ->
                    val percent = QuackGuardTools.strongPercent(items)
                    val count = if (items.size == 1) "1 item" else "${items.size} itens"
                    line.addView(ui.column().apply {
                        background = ui.card()
                        setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14))
                        layoutParams = ui.lp(0, weight = 1f, end = if (i == 0) 8 else 0)
                        isClickable = true
                        isFocusable = true
                        contentDescription = "$name, $count, $percent% fortes"
                        addView(ui.row().apply {
                            addView(View(activity).apply {
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(QuackGuardTools.categoryColor(name))
                                }
                                layoutParams = LinearLayout.LayoutParams(ui.dp(9), ui.dp(9))
                            })
                            addView(View(activity), ui.lp(0, 1, weight = 1f))
                            addView(ui.text("$percent% fortes", 11f, ui.faint))
                        })
                        addView(ui.text(name, 15f, ui.text, bold = true).apply {
                            layoutParams = ui.lp(top = 22)
                            maxLines = 2
                        })
                        addView(ui.text(count, 12f, ui.muted))
                        setOnClickListener {
                            val sorted = items.sortedBy { it.title.lowercase() }
                            AlertDialog.Builder(activity)
                                .setTitle(name)
                                .setItems(sorted.map { it.title }.toTypedArray()) { _, which ->
                                    close()
                                    openEntry(sorted[which].entry)
                                }
                                .setNegativeButton(android.R.string.cancel, null)
                                .show()
                        }
                    })
                }
                if (pair.size == 1) line.addView(View(activity), ui.lp(0, 1, weight = 1f))
                content.addView(line)
            }

            // Organizar em pastas reais
            content.addView(ui.row().apply {
                background = ui.card()
                setPadding(ui.dp(16), ui.dp(14), ui.dp(12), ui.dp(14))
                layoutParams = ui.lp(top = 16)
                addView(ui.column().apply {
                    layoutParams = ui.lp(0, weight = 1f, end = 12)
                    addView(ui.text("Mover para pastas reais", 15f, ui.text, bold = true))
                    addView(ui.text("Cria uma pasta por categoria no cofre.", 12f, ui.muted))
                })
                addView(ui.text("Organizar", 14f, ui.onAccent, bold = true).apply {
                    background = ui.shape(ui.accent, 12)
                    gravity = Gravity.CENTER
                    minHeight = ui.dp(44)
                    setPadding(ui.dp(16), 0, ui.dp(16), 0)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        close()
                        onOrganize()
                    }
                })
            })
        }
    }

    // ---------------------------------------------------------------- Adicionar senha

    private val FEATURED = listOf("Discord", "Instagram", "Binance", "Nubank", "Steam", "Gmail", "GitHub")

    fun showAddPlatform(
        activity: Activity,
        onSave: (title: String, url: String, user: String, password: String) -> Unit
    ) {
        page(activity, "De qual plataforma é?", "Nome, site e categoria entram sozinhos.") { ui, content, close ->
            var selected: QuackGuardTools.Platform? = null
            val tiles = mutableListOf<Pair<View, String>>()

            val selectedLabel = ui.text("", 13f, ui.muted).apply {
                layoutParams = ui.lp(top = 10)
                visibility = View.GONE
            }
            val otherField = EditText(activity).apply {
                hint = "Nome da plataforma"
                setHintTextColor(ui.faint)
                setTextColor(ui.text)
                background = ui.shape(ui.surface, 14, ui.outline)
                setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                layoutParams = ui.lp(top = 10)
                visibility = View.GONE
            }

            fun refreshTiles(selectedKey: String?) {
                tiles.forEach { (view, key) ->
                    val isOn = key == selectedKey
                    view.background = if (isOn) ui.shape(ColorUtils.withAlpha(ui.accent, 0.08f), 14, ui.accent, 2)
                    else ui.card()
                    view.isSelected = isOn
                }
            }

            fun select(platform: QuackGuardTools.Platform?) {
                selected = platform
                if (platform == null) {
                    refreshTiles("Outra")
                    otherField.visibility = View.VISIBLE
                    selectedLabel.visibility = View.GONE
                    otherField.requestFocus()
                } else {
                    refreshTiles(if (platform.name in FEATURED) platform.name else null)
                    otherField.visibility = View.GONE
                    val site = platform.url.removePrefix("https://").removePrefix("http://")
                    selectedLabel.text = "${platform.name}" +
                            (if (site.isNotEmpty()) " · $site" else "") +
                            " · " + QuackGuardTools.categoryOf("${platform.name} ${platform.url}")
                    selectedLabel.visibility = View.VISIBLE
                }
            }

            // Grade 4 x 2 de plataformas
            val featured = FEATURED.mapNotNull { n -> QuackGuardTools.PLATFORMS.firstOrNull { it.name == n } }
            val cells: List<Pair<String, QuackGuardTools.Platform?>> =
                featured.map { it.name to it } + ("Outra" to null)
            cells.chunked(4).forEach { chunk ->
                val line = ui.row().apply { layoutParams = ui.lp(top = 8) }
                chunk.forEachIndexed { i, (name, platform) ->
                    val tint = if (platform == null) ui.muted
                    else QuackGuardTools.categoryColor(QuackGuardTools.categoryOf("$name ${platform.url}"))
                    val tile = ui.column().apply {
                        gravity = Gravity.CENTER
                        background = ui.card()
                        setPadding(ui.dp(4), ui.dp(12), ui.dp(4), ui.dp(10))
                        layoutParams = ui.lp(0, weight = 1f, end = if (i < 3) 8 else 0)
                        isClickable = true
                        isFocusable = true
                        contentDescription = name
                        addView(ui.text(name.take(1).uppercase(), 14f, tint, bold = true).apply {
                            gravity = Gravity.CENTER
                            background = ui.shape(ColorUtils.withAlpha(tint, 0.16f), 8)
                            layoutParams = LinearLayout.LayoutParams(ui.dp(30), ui.dp(30))
                        })
                        addView(ui.text(name, 12f, ui.text).apply {
                            gravity = Gravity.CENTER
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            layoutParams = ui.lp(top = 6)
                        })
                        setOnClickListener { select(platform) }
                    }
                    tiles.add(tile to name)
                    line.addView(tile)
                }
                content.addView(line)
            }
            content.addView(ui.linkAction("Ver todas as plataformas", ui.accent).apply {
                setPadding(ui.dp(4), 0, ui.dp(4), 0)
                setOnClickListener {
                    val all = QuackGuardTools.PLATFORMS
                    AlertDialog.Builder(activity)
                        .setTitle("Plataformas")
                        .setItems(all.map { it.name }.toTypedArray()) { _, i -> select(all[i]) }
                        .setNegativeButton(android.R.string.cancel, null)
                        .show()
                }
            })
            content.addView(selectedLabel)
            content.addView(otherField)

            // Campos
            fun field(label: String, input: EditText, trailing: View? = null): View {
                return ui.row().apply {
                    background = ui.shape(ui.surface, 14, ui.outline)
                    setPadding(ui.dp(14), ui.dp(8), ui.dp(6), ui.dp(6))
                    layoutParams = ui.lp(top = 12)
                    addView(ui.column().apply {
                        layoutParams = ui.lp(0, weight = 1f)
                        addView(ui.text(label, 12f, ui.faint))
                        addView(input)
                    })
                    if (trailing != null) addView(trailing)
                }
            }
            fun bareInput(type: Int, a11y: String) = EditText(activity).apply {
                background = null
                setTextColor(ui.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setPadding(0, ui.dp(2), 0, ui.dp(6))
                inputType = type
                contentDescription = a11y
            }
            val userInput = bareInput(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                "Usuário ou e-mail"
            )
            val passInput = bareInput(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                "Senha"
            ).apply {
                transformationMethod = PasswordTransformationMethod.getInstance()
            }
            val eye = ui.icon(R.drawable.ic_qg_eye, ui.faint, 22).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                contentDescription = "Mostrar senha"
                setPadding(ui.dp(13), ui.dp(13), ui.dp(13), ui.dp(13))
                layoutParams = LinearLayout.LayoutParams(ui.dp(48), ui.dp(48))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    val hidden = passInput.transformationMethod != null
                    passInput.transformationMethod =
                        if (hidden) null else PasswordTransformationMethod.getInstance()
                    passInput.setSelection(passInput.text.length)
                    contentDescription = if (hidden) "Esconder senha" else "Mostrar senha"
                    ImageViewCompat.setImageTintList(this,
                        android.content.res.ColorStateList.valueOf(if (hidden) ui.accent else ui.faint))
                }
            }
            content.addView(field("Usuário ou e-mail", userInput))
            content.addView(field("Senha", passInput, eye))

            // Barra de forca
            val segments = (0 until 4).map {
                View(activity).apply {
                    background = ui.shape(ui.outline, 3)
                    layoutParams = ui.lp(0, ui.dp(5), weight = 1f, end = 6)
                }
            }
            val strengthLabel = ui.text("", 12f, ui.faint, bold = true).apply {
                layoutParams = ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = ui.dp(4)
                }
            }
            content.addView(ui.row().apply {
                layoutParams = ui.lp(top = 12)
                segments.forEach { addView(it) }
                addView(strengthLabel)
            })
            fun updateStrength() {
                val level = PasswordHealth.strength(activity, passInput.text)
                val color = when (level) {
                    1 -> ui.bad
                    2 -> ui.warn
                    else -> ui.good
                }
                segments.forEachIndexed { i, v ->
                    v.background = ui.shape(if (i < level) color else ui.outline, 3)
                }
                strengthLabel.text = when (level) {
                    0 -> ""
                    1 -> "Fraca"
                    2 -> "Média"
                    3 -> "Forte"
                    else -> "Excelente"
                }
                strengthLabel.setTextColor(color)
            }
            passInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) = updateStrength()
            })

            // Acoes
            content.addView(ui.row().apply {
                layoutParams = ui.lp(top = 20)
                addView(ui.button("Gerar", false, R.drawable.ic_qg_bolt).apply {
                    layoutParams = ui.lp(0, weight = 1f, end = 10)
                    setOnClickListener {
                        passInput.setText(QuackGuardTools.generatePassword())
                        passInput.setSelection(passInput.text.length)
                    }
                })
                addView(ui.button("Guardar no cofre", true).apply {
                    layoutParams = ui.lp(0, weight = 2f)
                    setOnClickListener {
                        val platform = selected
                        val name = platform?.name ?: otherField.text.toString().trim()
                        val user = userInput.text.toString().trim()
                        val password = passInput.text.toString()
                        when {
                            platform == null && otherField.visibility != View.VISIBLE ->
                                Toast.makeText(activity, "Escolha a plataforma.", Toast.LENGTH_SHORT).show()
                            name.isEmpty() ->
                                Toast.makeText(activity, "Digite o nome da plataforma.", Toast.LENGTH_SHORT).show()
                            user.isEmpty() && password.isEmpty() ->
                                Toast.makeText(activity, "Preencha o usuário ou a senha.", Toast.LENGTH_SHORT).show()
                            else -> {
                                onSave(name, platform?.url ?: "", user, password)
                                close()
                            }
                        }
                    }
                })
            })
        }
    }

    /** Cor com transparencia, para fundos suaves de icones e selecao. */
    private object ColorUtils {
        fun withAlpha(color: Int, alpha: Float): Int =
            Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
    }
}
