package com.wasimaster.wmkeyboard.ime.ui.gallery

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.wasimaster.wmkeyboard.ime.ui.frostGlass
import com.wasimaster.wmkeyboard.core.theme.FrostSurface
import com.wasimaster.wmkeyboard.core.icons.symbols.automirrored.outlined.Sort
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Close
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.ExpandMore
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.FileOpen
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoLibrary
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Search
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Settings
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.UnfoldLess
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.UnfoldMore
import com.wasimaster.wmkeyboard.core.media.gallery.AlbumKind
import com.wasimaster.wmkeyboard.core.media.gallery.AlbumSort
import com.wasimaster.wmkeyboard.core.media.gallery.GalleryAlbum
import com.wasimaster.wmkeyboard.core.media.gallery.GalleryFilter
import com.wasimaster.wmkeyboard.core.media.gallery.GalleryStore
import com.wasimaster.wmkeyboard.core.settings.GalleryCaption
import com.wasimaster.wmkeyboard.ime.FocusRegion
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.ime.R
import com.wasimaster.wmkeyboard.ime.gallery.GalleryAction
import com.wasimaster.wmkeyboard.ime.gallery.GalleryCallbacks
import com.wasimaster.wmkeyboard.ime.gallery.GalleryNotice
import com.wasimaster.wmkeyboard.ime.gallery.GalleryTextField
import com.wasimaster.wmkeyboard.ime.gallery.GalleryUi
import com.wasimaster.wmkeyboard.ime.gallery.immich.ImmichLibrary
import com.wasimaster.wmkeyboard.ime.ui.FullBleedTool
import com.wasimaster.wmkeyboard.ime.ui.LocalKbTheme
import com.wasimaster.wmkeyboard.ime.ui.PanelFocusTarget
import com.wasimaster.wmkeyboard.ime.ui.ToolPanelChip
import com.wasimaster.wmkeyboard.ime.ui.cardShape
import com.wasimaster.wmkeyboard.ime.ui.chipBorder
import com.wasimaster.wmkeyboard.ime.ui.clock.Banner
import com.wasimaster.wmkeyboard.ime.ui.clock.EmptyState
import com.wasimaster.wmkeyboard.ime.ui.clock.PillButton
import com.wasimaster.wmkeyboard.ime.ui.clock.clockChip
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelField
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelHeaderButton
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelHeaderChips
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelHeaderGap
import com.wasimaster.wmkeyboard.ime.ui.kit.panelHeaderField
import com.wasimaster.wmkeyboard.ime.ui.kit.panelTabHeight

/**
 * The gallery tool (#708): the phone's photos and videos in a sheet that
 * opens at the keyboard's height and grows to nearly the whole screen, like
 * Telegram's attach sheet. Albums and a filter up top, the grid, and once
 * something is picked a bar to caption, size and send it. The viewer and the
 * editor take the whole sheet at its tallest.
 */
@Composable
internal fun GalleryPanel(
    state: KeyboardUiState,
    callbacks: GalleryCallbacks,
    onClose: () -> Unit,
) {
    // Disabled in custom slim build
}

@Composable
internal fun albumName(album: GalleryAlbum): String = when (album.kind) {
    AlbumKind.RECENTS -> stringResource(R.string.ime_gallery_album_recents)
    AlbumKind.FAVORITES -> stringResource(R.string.ime_gallery_album_favorites)
    AlbumKind.VIDEOS -> stringResource(R.string.ime_gallery_album_videos)
    AlbumKind.GIFS -> stringResource(R.string.ime_gallery_album_gifs)
    AlbumKind.SCREENSHOTS -> stringResource(R.string.ime_gallery_album_screenshots)
    AlbumKind.CAMERA -> stringResource(R.string.ime_gallery_album_camera)
    AlbumKind.SENT -> stringResource(R.string.ime_gallery_album_sent)
    AlbumKind.BUCKET -> album.name?.ifBlank { null } ?: stringResource(R.string.ime_gallery_album_unnamed)
    AlbumKind.IMMICH -> stringResource(R.string.ime_gallery_album_immich)
    AlbumKind.IMMICH_ALBUM -> album.name?.ifBlank { null } ?: stringResource(R.string.ime_gallery_album_unnamed)
}

