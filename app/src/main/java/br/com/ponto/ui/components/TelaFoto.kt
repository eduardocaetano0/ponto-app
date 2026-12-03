package br.com.ponto.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.ponto.data.TipoMarcacao
import br.com.ponto.ui.theme.AcaiEscuro
import br.com.ponto.ui.theme.Branco
import br.com.ponto.ui.theme.Roxo
import java.io.File

/**
 * Câmera frontal → tirar foto → conferir → enviar.
 * A foto vai para um arquivo temporário; quem grava de vez é o repositório, junto com a marcação.
 */
@Composable
fun TelaFoto(
    tipo: TipoMarcacao,
    onEnviar: (File) -> Unit,
    onErro: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permitido by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permitido = it
    }
    var foto by remember { mutableStateOf<File?>(null) }
    var captura by remember { mutableStateOf<ImageCapture?>(null) }
    val forma = RoundedCornerShape(18.dp)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().weight(1f).clip(forma).background(AcaiEscuro),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !permitido -> Text(
                    "Para registrar o ponto com foto, permita o uso da câmera.",
                    color = Branco,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )

                foto != null -> {
                    val arquivo = foto!!
                    val bmp = remember(arquivo) { carregarFoto(arquivo) }
                    if (bmp != null) {
                        Image(
                            bmp.asImageBitmap(),
                            contentDescription = "Sua foto",
                            contentScale = ContentScale.Crop,
                            // espelhado, igual ao que a pessoa viu na prévia
                            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = -1f },
                        )
                    }
                }

                else -> PreviewCamera(
                    onPronta = { captura = it },
                    onErro = onErro,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                !permitido -> BotaoAcao(
                    "Permitir câmera", Icons.Filled.PhotoCamera, Roxo, Modifier.weight(1f),
                ) { pedirPermissao.launch(Manifest.permission.CAMERA) }

                foto == null -> BotaoAcao(
                    "Tirar foto para ${tipo.rotulo.lowercase()}", Icons.Filled.PhotoCamera, Roxo, Modifier.weight(1f),
                ) {
                    val c = captura ?: return@BotaoAcao
                    val destino = File(context.cacheDir, "foto_ponto.jpg")
                    c.takePicture(
                        ImageCapture.OutputFileOptions.Builder(destino).build(),
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                                foto = destino
                            }

                            override fun onError(e: ImageCaptureException) {
                                onErro("Não foi possível tirar a foto. Tente de novo.")
                            }
                        },
                    )
                }

                else -> {
                    OutlinedButton(
                        onClick = { foto?.delete(); foto = null },
                        border = BorderStroke(1.5.dp, Roxo),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Roxo),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Filled.Replay, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tirar outra", style = MaterialTheme.typography.titleMedium)
                    }
                    BotaoAcao("Enviar", Icons.AutoMirrored.Filled.Send, Roxo, Modifier.weight(1f)) {
                        foto?.let(onEnviar)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCamera(onPronta: (ImageCapture?) -> Unit, onErro: (String) -> Unit) {
    val context = LocalContext.current
    val dono = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(dono) {
        var ativo = true
        val executor = ContextCompat.getMainExecutor(context)
        val futuro = ProcessCameraProvider.getInstance(context)
        futuro.addListener({
            // Saiu da tela antes da câmera ficar pronta: não liga mais.
            if (!ativo) return@addListener
            try {
                val provider = futuro.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                // 640x480 em JPEG 80: uns 60 KB, longe do limite de 2 MB do servidor e suficiente para o rosto.
                val captura = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                            )
                            .build()
                    )
                    .setJpegQuality(80)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(dono, CameraSelector.DEFAULT_FRONT_CAMERA, preview, captura)
                onPronta(captura)
            } catch (e: Exception) {
                onErro("Câmera frontal indisponível neste aparelho.")
            }
        }, executor)

        onDispose {
            ativo = false
            onPronta(null)
            // Desliga mesmo que a câmera ainda esteja iniciando (antes só desligava se já estivesse pronta).
            futuro.addListener({ runCatching { futuro.get().unbindAll() } }, executor)
        }
    }

    AndroidView({ previewView }, Modifier.fillMaxSize())
}

@Composable
private fun BotaoAcao(
    texto: String,
    icone: androidx.compose.ui.graphics.vector.ImageVector,
    cor: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = cor, contentColor = Branco),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Icon(icone, null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.titleMedium)
    }
}

/** Lê a foto já na orientação certa (a câmera grava a rotação no EXIF) e reduzida para a tela. */
private fun carregarFoto(arquivo: File): Bitmap? {
    val bmp = BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply { inSampleSize = 2 })
        ?: return null
    val graus = when (ExifInterface(arquivo.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (graus == 0f) return bmp
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(graus) }, true)
}
