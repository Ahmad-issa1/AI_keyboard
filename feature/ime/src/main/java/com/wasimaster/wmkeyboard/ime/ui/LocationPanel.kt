package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wasimaster.wmkeyboard.core.icons.IconSlots
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.BookmarkAdd
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Computer
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Delete
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Link
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.LocationOn
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MoreVert
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.MyLocation
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.OpenInNew
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.PhotoCamera
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Place
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.Refresh
import com.wasimaster.wmkeyboard.core.icons.symbols.outlined.WbSunny
import com.wasimaster.wmkeyboard.core.location.GeoPoint
import com.wasimaster.wmkeyboard.core.location.LocationFix
import com.wasimaster.wmkeyboard.core.location.LocationFormat
import com.wasimaster.wmkeyboard.core.location.LocationFormatter
import com.wasimaster.wmkeyboard.core.location.LocationGrant
import com.wasimaster.wmkeyboard.core.location.LocationPrecision
import com.wasimaster.wmkeyboard.core.location.MapTiles
import com.wasimaster.wmkeyboard.core.location.ParsedLocation
import com.wasimaster.wmkeyboard.core.location.PlusCode
import com.wasimaster.wmkeyboard.core.location.SavedPlace
import com.wasimaster.wmkeyboard.core.settings.LocationSettings
import com.wasimaster.wmkeyboard.core.settings.ToolbarTool
import com.wasimaster.wmkeyboard.core.theme.FrostSurface
import com.wasimaster.wmkeyboard.ime.FocusRegion
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import com.wasimaster.wmkeyboard.ime.PanelMode
import com.wasimaster.wmkeyboard.ime.R
import com.wasimaster.wmkeyboard.ime.location.AddressState
import com.wasimaster.wmkeyboard.ime.location.FoundOrigin
import com.wasimaster.wmkeyboard.ime.location.FoundPlace
import com.wasimaster.wmkeyboard.ime.location.LocationStatus
import com.wasimaster.wmkeyboard.ime.location.LocationTab
import com.wasimaster.wmkeyboard.ime.location.LocationUi
import com.wasimaster.wmkeyboard.ime.location.currentShare
import com.wasimaster.wmkeyboard.ime.location.formatOr
import com.wasimaster.wmkeyboard.ime.location.precisionOr
import com.wasimaster.wmkeyboard.ime.location.share
import java.util.Date
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.wasimaster.wmkeyboard.common.R as CommonR
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelHeaderChips
import com.wasimaster.wmkeyboard.ime.ui.kit.PanelMetrics

/** What the Location panel hands back (#350); one bundle, see [ToolHoldCallbacks]. */
data class LocationCallbacks(
    val state: StateFlow<LocationUi> = MutableStateFlow(LocationUi()),
    val onLocate: () -> Unit = {},
    val onTab: (LocationTab) -> Unit = {},
    val onPrecision: () -> Unit = {},
    val onFormat: (LocationFormat) -> Unit = {},
    /** A held format chip: make it what Insert types from now on. */
    val onFormatDefault: (LocationFormat) -> Unit = {},
    val onInsert: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onOpenMaps: (GeoPoint, String?) -> Unit = { _, _ -> },
    val onUseForWeather: (GeoPoint, String?) -> Unit = { _, _ -> },
    val onPlace: (Long) -> Unit = {},
    val onPlaceMore: (Long) -> Unit = {},
    val onPlaceDelete: (Long) -> Unit = {},
    val onAllowPrecise: () -> Unit = {},
    val onServicesSettings: () -> Unit = {},
    /** "Use my location" on the weather and compass panels. */
    val onUseMyLocationForTools: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    /** The camera, with its location stamp on for one photo. */
    val onPhoto: () -> Unit = {},
    /** The camera's stamp or caption, or the compass, wants a reading with this panel closed. */
    val onLocateQuietly: () -> Unit = {},
    /** A place from the Found tab, typed in the picked format. */
    val onInsertPoint: (GeoPoint, String?) -> Unit = { _, _ -> },
    val onSavePoint: (GeoPoint, String?) -> Unit = { _, _ -> },
    /** Points the compass at a place, and opens it. */
    val onCompassTo: (GeoPoint, String?) -> Unit = { _, _ -> },
    val onCompassClear: () -> Unit = {},
    /** Sends a place to the paired KDE Connect computer as a map link. */
    val onSendToComputer: (GeoPoint, String?) -> Unit = { _, _ -> },
    /** The camera's caption: the place as text, before the photo. */
    val onCaption: () -> Unit = {},
    /** The camera read [LocationUi.stampOnce]. */
    val onStampConsumed: () -> Unit = {},
)

/**
 * The Location tool (#350).
 *
 * **Here** is the phone's position: a dial, not a map, because a map needs
 * tiles from a server that would learn where the user is every time the panel
 * opened. The dial shows what a map would have been checked for: how sure the
 * reading is (the ring), and, at a coarser precision, the cell actually shared
 * and where in it the user really is. The address under it is the check that
 * it is the right street. Pick a format, see exactly what will be typed, tap
 * Insert.
 *
 * **Places** are the ones the user saved: tap to insert, no permission and no
 * network needed.
 */
@Composable
internal fun LocationPanel(
    state: KeyboardUiState,
    callbacks: LocationCallbacks,
    onClose: () -> Unit,
) {
    // Disabled in custom slim build
}

internal fun compassPoint(bearing: Double): String {
    val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    return names[(((bearing % 360) + 360) % 360 + 22.5).toInt() / 45 % 8]
}

/** Map tiles already fetched for the dial, by server and tile; small, in memory only. */
