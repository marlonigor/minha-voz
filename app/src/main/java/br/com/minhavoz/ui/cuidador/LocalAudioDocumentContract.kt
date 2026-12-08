package br.com.minhavoz.ui.cuidador

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts

/** Pede um documento local sem permissao ampla. Exemplo: launcher.launch(arrayOf("audio/mpeg")). */
class LocalAudioDocumentContract : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}
