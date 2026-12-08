package br.com.minhavoz

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import br.com.minhavoz.core.audio.AndroidControladorVolumeAlarme
import br.com.minhavoz.core.audio.AndroidSintetizadorVoz
import br.com.minhavoz.core.audio.AndroidVozGravadaPlayer
import br.com.minhavoz.core.audio.AudioFocusController
import br.com.minhavoz.core.audio.CartaoAudioPlayer
import br.com.minhavoz.core.audio.GerenciadorChamadoUrgente
import br.com.minhavoz.core.audio.OrquestradorAudioCartao
import br.com.minhavoz.core.audio.PadraoGerenciadorChamadoUrgente
import br.com.minhavoz.core.data.AssetJsonDataSource
import br.com.minhavoz.core.data.RoomCartaoRepository
import br.com.minhavoz.core.data.local.MinhaVozDatabase
import br.com.minhavoz.core.feedback.AndroidControladorFeedbackTatil
import br.com.minhavoz.ui.cartoes.GradeCartoesScreen
import br.com.minhavoz.ui.cartoes.GradeCartoesViewModel
import br.com.minhavoz.ui.cartoes.GradeCartoesViewModelFactory
import br.com.minhavoz.ui.feedback.LocalControladorFeedbackTatil
import br.com.minhavoz.core.audio.recordings.AndroidAudioRecordingProbe
import br.com.minhavoz.core.audio.recordings.FamilyVoiceImports
import br.com.minhavoz.core.audio.recordings.LocalVoiceRecordingPaths
import br.com.minhavoz.core.audio.recordings.LocalVoiceRecordingStore
import br.com.minhavoz.ui.cuidador.VoiceImportController

/**
 * Ponto de entrada principal do aplicativo MinhaVoz.
 * Configura o suporte a edge-to-edge e injeta o composable raiz com a grade de cartoes.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: GradeCartoesViewModel by viewModels {
        val dataSource = AssetJsonDataSource(applicationContext, "cartoes.json")
        val database = MinhaVozDatabase.construir(applicationContext)
        val repository = RoomCartaoRepository(database.cartaoDao(), dataSource)
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val audioFocusController = AudioFocusController(audioManager)
        val sintetizador = AndroidSintetizadorVoz(applicationContext, audioFocusController)
        val audioPlayer = criarAudioPlayer(audioFocusController, sintetizador)
        val gerenciadorUrgente = criarGerenciadorUrgente(audioPlayer, audioManager)
        val verificador = br.com.minhavoz.core.audio.AndroidVerificadorRecursosVoz(applicationContext, sintetizador)
        GradeCartoesViewModelFactory(repository, audioPlayer, gerenciadorUrgente, verificador,
            createVoiceImports(repository, audioFocusController))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val feedbackTatil = AndroidControladorFeedbackTatil(applicationContext)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalControladorFeedbackTatil provides feedbackTatil) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        GradeCartoesScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onResume(): Unit {
        super.onResume()
        viewModel.refreshSpeechDiagnostics()
    }

    override fun onStop(): Unit {
        viewModel.stopFamilyVoicePreview()
        super.onStop()
    }

    private fun criarAudioPlayer(
        audioFocusController: AudioFocusController,
        sintetizador: AndroidSintetizadorVoz
    ): CartaoAudioPlayer {
        val gravador = AndroidVozGravadaPlayer(applicationContext, audioFocusController)
        return OrquestradorAudioCartao(gravador, sintetizador)
    }

    private fun createVoiceImports(repository: RoomCartaoRepository, focus: AudioFocusController): VoiceImportController {
        val paths: LocalVoiceRecordingPaths = LocalVoiceRecordingPaths(noBackupFilesDir, cacheDir)
        val files: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths, AndroidAudioRecordingProbe())
        return VoiceImportController(FamilyVoiceImports(repository, files), AndroidVozGravadaPlayer(applicationContext, focus))
    }

    private fun criarGerenciadorUrgente(
        audioPlayer: CartaoAudioPlayer,
        audioManager: AudioManager
    ): GerenciadorChamadoUrgente {
        val controladorVolume = AndroidControladorVolumeAlarme(audioManager)
        return PadraoGerenciadorChamadoUrgente(audioPlayer, controladorVolume)
    }
}
