package com.kunzisoft.keepass.pcbridge

import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import com.kunzisoft.keepass.database.ContextualDatabase

/** Versao normal (sem internet): a ponte com o PC nao existe aqui. */
object PcBridge {
    fun show(activity: FragmentActivity, database: ContextualDatabase) {
        Toast.makeText(
            activity,
            "Disponível só na versão QuackGuard PC (build librePc).",
            Toast.LENGTH_LONG
        ).show()
    }
}

