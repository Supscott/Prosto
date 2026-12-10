package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.DarkSurfaceVariant
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.ProstoBrandPrimary
import com.jestk.browser.ui.theme.ProstoMutedSlate
import com.jestk.browser.ui.theme.ProstoPaleBlue
import java.util.Locale

/** The coloured tile of a file type. Its colours are content colours and do not follow the scheme. */
@Composable
internal fun DownloadFileTile(
    fileName: String,
    mimeType: String?,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val (icon, bgLight, bgDark, tintLight, tintDark) =
        when (resolveFileCategory(fileName, mimeType)) {
            FileCategory.IMAGE -> {
                CategoryStyle(
                    Icons.Default.Image,
                    Color(0xFFE0F2FE),
                    Color(0xFF0C4A6E),
                    Color(0xFF0284C7),
                    Color(0xFF38BDF8),
                )
            }

            FileCategory.VIDEO -> {
                CategoryStyle(
                    Icons.Default.VideoFile,
                    ProstoPaleBlue,
                    Color(0xFF00504A),
                    ProstoBrandPrimary,
                    Color(0xFF6FD9CE),
                )
            }

            FileCategory.AUDIO -> {
                CategoryStyle(
                    Icons.Default.AudioFile,
                    Color(0xFFFCE7F3),
                    Color(0xFF831843),
                    Color(0xFFDB2777),
                    Color(0xFFF472B6),
                )
            }

            FileCategory.DOCUMENT -> {
                CategoryStyle(
                    Icons.Default.Description,
                    Color(0xFFFEF3C7),
                    Color(0xFF78350F),
                    Color(0xFFD97706),
                    Color(0xFFFBBF24),
                )
            }

            FileCategory.ARCHIVE -> {
                CategoryStyle(
                    Icons.Default.FolderZip,
                    Color(0xFFEDE9FE),
                    Color(0xFF4C1D95),
                    Color(0xFF7C3AED),
                    Color(0xFFA78BFA),
                )
            }

            FileCategory.APK -> {
                CategoryStyle(
                    Icons.Default.Android,
                    Color(0xFFDCFCE7),
                    Color(0xFF14532D),
                    Color(0xFF16A34A),
                    Color(0xFF4ADE80),
                )
            }

            FileCategory.OTHER -> {
                CategoryStyle(
                    Icons.AutoMirrored.Filled.InsertDriveFile,
                    ProstoPaleBlue,
                    DarkSurfaceVariant,
                    ProstoMutedSlate,
                    ProstoMutedSlate,
                )
            }
        }

    Box(
        modifier =
            modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isDark) bgDark else bgLight),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isDark) tintDark else tintLight,
            modifier = Modifier.size(22.dp),
        )
    }
}

private data class CategoryStyle(
    val icon: ImageVector,
    val bgLight: Color,
    val bgDark: Color,
    val tintLight: Color,
    val tintDark: Color,
)

private enum class FileCategory {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    APK,
    OTHER,
}

private fun resolveFileCategory(
    fileName: String,
    mimeType: String?,
): FileCategory {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val mime = mimeType?.lowercase(Locale.ROOT) ?: ""

    return when {
        mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "bmp", "ico") -> {
            FileCategory.IMAGE
        }

        mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "flv") -> {
            FileCategory.VIDEO
        }

        mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "wma") -> {
            FileCategory.AUDIO
        }

        mime.contains("pdf") || ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "csv") -> {
            FileCategory.DOCUMENT
        }

        mime.contains("zip") || mime.contains("tar") || mime.contains("rar") ||
            ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> {
            FileCategory.ARCHIVE
        }

        mime.contains("android.package-archive") || ext == "apk" -> {
            FileCategory.APK
        }

        else -> {
            FileCategory.OTHER
        }
    }
}
