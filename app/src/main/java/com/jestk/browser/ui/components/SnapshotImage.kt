package com.jestk.browser.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.jestk.browser.engine.SnapshotEngine
import java.io.File

/**
 * A tab snapshot loaded from [path], or [fallback] when there is none or it cannot be read.
 * [onShown] comes when it is decoded and the next frame draws it. Coil reads the file off the main thread; never call `File.exists()` during composition.
 */
@Composable
fun SnapshotImage(
    path: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    onShown: () -> Unit = {},
    fallback: @Composable () -> Unit,
) {
    val version = SnapshotEngine.version(path)
    var failed by remember(path, version) { mutableStateOf(path.isNullOrBlank()) }
    if (failed || path == null) {
        fallback()
        return
    }
    key(version) {
        AsyncImage(
            model = File(path),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alignment = alignment,
            modifier = modifier,
            onSuccess = { onShown() },
            onError = { failed = true },
        )
    }
}
