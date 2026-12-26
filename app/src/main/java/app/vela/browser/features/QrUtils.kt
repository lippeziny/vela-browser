// language: Kotlin, file: QrUtils.kt
package app.vela.browser.features

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * Geração e leitura de QR codes com o núcleo do ZXing
 * (com.google.zxing:core:3.5.3).
 *
 * Geração: QRCodeWriter -> BitMatrix -> Bitmap ARGB_8888 com zona silenciosa.
 * Leitura: Bitmap -> RGBLuminanceSource -> HybridBinarizer -> MultiFormatReader
 * restrito a QR_CODE, com TRY_HARDER.
 */
object QrUtils {
    private const val MAX_DECODE_DIMENSION = 2000
    private const val DEFAULT_QR_SIZE = 640
    private const val QUIET_ZONE_MODULES = 4
    private const val NO_QR_MESSAGE = "Nenhum QR encontrado na imagem"

    /**
     * Gera um QR code com [text] em um Bitmap de [size] x [size] pixels.
     * Retorna null se o texto estiver vazio, se o conteúdo exceder a capacidade
     * do QR ou se o ZXing recusar os parâmetros.
     * [dark] e [light] são cores ARGB; o padrão é tinta escura sobre branco.
     */
    fun generateQr(
        text: String,
        size: Int = DEFAULT_QR_SIZE,
        dark: Int = 0xFF0B1020.toInt(),
        light: Int = 0xFFFFFFFF.toInt()
    ): Bitmap? {
        if (text.isBlank()) return null
        if (size <= 0) return null
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"
            hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
            hints[EncodeHintType.MARGIN] = QUIET_ZONE_MODULES
            val matrix: BitMatrix = QRCodeWriter().encode(
                text,
                BarcodeFormat.QR_CODE,
                size,
                size,
                hints
            )
            val width = matrix.width
            val height = matrix.height
            if (width <= 0 || height <= 0) {
                null
            } else {
                val pixels = IntArray(width * height)
                for (y in 0 until height) {
                    val rowOffset = y * width
                    for (x in 0 until width) {
                        pixels[rowOffset + x] = if (matrix.get(x, y)) dark else light
                    }
                }
                Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /**
     * Decodifica um QR code contido em [bitmap]. Imagens com lado maior que
     * 2000 px são reduzidas antes da leitura. Retorna null se nada for achado.
     */
    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            if (bitmap.isRecycled) {
                null
            } else {
                val work = scaleDown(bitmap, MAX_DECODE_DIMENSION)
                val width = work.width
                val height = work.height
                if (width <= 0 || height <= 0) {
                    null
                } else {
                    val pixels = IntArray(width * height)
                    work.getPixels(pixels, 0, width, 0, 0, width, height)
                    val source = RGBLuminanceSource(width, height, pixels)
                    val binary = BinaryBitmap(HybridBinarizer(source))
                    val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java)
                    hints[DecodeHintType.TRY_HARDER] = true
                    hints[DecodeHintType.POSSIBLE_FORMATS] = listOf(BarcodeFormat.QR_CODE)
                    hints[DecodeHintType.CHARACTER_SET] = "UTF-8"
                    val reader = MultiFormatReader()
                    reader.setHints(hints)
                    try {
                        val result = reader.decodeWithState(binary)
                        result?.text?.takeIf { it.isNotBlank() }
                    } finally {
                        reader.reset()
                    }
                }
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    /**
     * Carrega a imagem de [uri] pelo ContentResolver, reduz se necessário e
     * tenta decodificar um QR code. Faz E/S: chame de uma thread de fundo.
     *
     * Retorna Result.failure("Nenhum QR encontrado na imagem") quando a imagem
     * é lida mas não contém QR legível.
     */
    fun decodeQr(context: Context, uri: Uri): Result<String> {
        val bitmap: Bitmap = try {
            val stream = context.contentResolver.openInputStream(uri)
            val decoded = stream?.use { input -> BitmapFactory.decodeStream(input) }
            decoded ?: return Result.failure(Exception("Não foi possível abrir a imagem selecionada."))
        } catch (_: SecurityException) {
            return Result.failure(Exception("Sem permissão para ler a imagem selecionada."))
        } catch (_: OutOfMemoryError) {
            return Result.failure(Exception("A imagem é grande demais para ser lida."))
        } catch (e: Exception) {
            return Result.failure(Exception("Não foi possível abrir a imagem: ${e.message ?: "erro desconhecido"}."))
        }
        val text = decodeQrFromBitmap(bitmap)
        return if (text.isNullOrBlank()) {
            Result.failure(Exception(NO_QR_MESSAGE))
        } else {
            Result.success(text)
        }
    }

    /** Reduz [bitmap] proporcionalmente para que o maior lado não passe de [maxDimension]. */
    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val largest = maxOf(width, height)
        if (largest <= maxDimension || largest <= 0) return bitmap
        val scale = maxDimension.toFloat() / largest.toFloat()
        val targetWidth = maxOf(1, (width * scale).toInt())
        val targetHeight = maxOf(1, (height * scale).toInt())
        val scaled: Bitmap? = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        return scaled ?: bitmap
    }
}
