package com.lorenzozemp.recur.ui.paper

import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.lorenzozemp.recur.R
import com.lorenzozemp.recur.ui.theme.LocalRecurDarkTheme
import com.lorenzozemp.recur.ui.theme.RecurDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private data class PaperGrainKey(val darkTheme: Boolean, val tileSizePx: Float)

private val paperGrainCache = ConcurrentHashMap<PaperGrainKey, ShaderBrush>()

/**
 * The root of every screen: the paper colour with the grain texture tiled
 * over it, edge to edge.
 *
 * The texture is drawn, not placed as an Image, so it never appears to
 * TalkBack and never takes part in layout.
 */
@Composable
fun PaperScreen(
    modifier: Modifier = Modifier,
    showTexture: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().paper(showTexture)) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

/** Draws the paper colour with the grain tiled over it behind this element. */
@Composable
fun Modifier.paper(showTexture: Boolean = true): Modifier {
    val paper = MaterialTheme.colorScheme.surface
    if (!showTexture) return drawBehind { drawRect(paper) }
    val darkTheme = LocalRecurDarkTheme.current
    val tileSizePx = with(LocalDensity.current) { RecurDimens.paperTile.toPx() }
    val context = LocalContext.current.applicationContext
    val key = remember(darkTheme, tileSizePx) { PaperGrainKey(darkTheme, tileSizePx) }
    val cached = paperGrainCache[key]
    val grain by produceState<ShaderBrush?>(cached, darkTheme, tileSizePx) {
        val hit = paperGrainCache[key]
        if (hit != null) {
            value = hit
            return@produceState
        }
        value = null
        val decoded = withContext(Dispatchers.IO) {
            val resId = if (darkTheme) R.drawable.paper_texture_dark else R.drawable.paper_texture_light
            val bitmap = BitmapFactory.decodeResource(context.resources, resId) ?: return@withContext null
            // The bitmap is 768px wide. Scaling the shader keeps one tile at 256dp
            // on every screen density instead of shrinking the grain on sharper ones.
            val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            val scale = tileSizePx / bitmap.width
            shader.setLocalMatrix(Matrix().apply { setScale(scale, scale) })
            ShaderBrush(shader)
        }
        if (decoded != null) {
            if (paperGrainCache.size >= 4) paperGrainCache.clear()
            value = paperGrainCache.putIfAbsent(key, decoded) ?: decoded
        }
    }
    return drawBehind {
        drawRect(paper)
        val brush = cached ?: grain
        if (brush != null) drawRect(brush)
    }
}
