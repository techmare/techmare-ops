package ma.techmare.ops.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Photos are shrunk on the phone before upload, exactly like the web backoffice:
 * a 1 400 px WebP for product pages, an 800 px one for phones and a 480 px square thumbnail.
 */
object Photos {
    suspend fun prepare(ctx: Context, uri: Uri): JSONObject = withContext(Dispatchers.Default) {
        val bmp = decode(ctx, uri)
        val full = encode(scale(bmp, 1400, false), 80)
        val mid = encode(scale(bmp, 800, false), 78)
        val thumb = encode(scale(bmp, 480, true), 72)
        JSONObject().put("data", full).put("mid", mid).put("thumb", thumb).put("mime", "image/webp")
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap =
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val s = info.size; val m = max(s.width, s.height)
                if (m > 2800) { val f = 2800f / m; d.setTargetSize((s.width * f).roundToInt(), (s.height * f).roundToInt()) }
            }
        } else {
            ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) } ?: error("Photo illisible")
        }

    private fun scale(b: Bitmap, maxSide: Int, square: Boolean): Bitmap {
        var src = b
        if (square) { val side = min(b.width, b.height); src = Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side) }
        val f = min(1f, maxSide.toFloat() / max(src.width, src.height))
        return if (f >= 1f) src else Bitmap.createScaledBitmap(src, (src.width * f).roundToInt(), (src.height * f).roundToInt(), true)
    }

    @Suppress("DEPRECATION")
    private fun encode(b: Bitmap, q: Int): String {
        val out = ByteArrayOutputStream()
        b.compress(if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP, q, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
