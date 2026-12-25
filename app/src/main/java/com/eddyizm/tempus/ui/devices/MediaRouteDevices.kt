package com.eddyizm.tempus.ui.devices

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.eddyizm.tempus.R
import com.eddyizm.tempus.lan.LanRemoteSession
import com.eddyizm.tempus.upnp.UpnpRouteProvider
import com.eddyizm.tempus.upnp.UpnpRouteServices
import com.eddyizm.tempus.util.Flavors
import com.eddyizm.tempus.util.Preferences
import kotlinx.coroutines.delay

internal class MediaRouteDevices(private val context: Context) : DeviceSource {
    private val router = MediaRouter.getInstance(context)

    override fun isOffered(): Boolean = Preferences.isUpnpEnabled() || Flavors.isCastAvailable(context)

    override fun active(): ActiveDevice? =
        router.selectedRoute.takeUnless { it.playsOnThisDevice || LanRemoteSession.isActive() }?.let { ActiveDevice(it.kind(), it.name) }

    override fun watch(onChange: () -> Unit): () -> Unit {
        val callback = routeChanges(onChange)
        router.addCallback(MediaRouteSelector.EMPTY, callback, MediaRouter.CALLBACK_FLAG_UNFILTERED_EVENTS)
        return { router.removeCallback(callback) }
    }

    override fun stop() {
        if (!router.selectedRoute.playsOnThisDevice) router.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
    }

    @Composable
    override fun Section(sheet: DevicesSheetScope) {
        val rows = rememberRoutes()
        val search = rememberUpnpSearch()
        SectionLabel(stringResource(R.string.devices_network))
        rows.forEach { row ->
            DeviceRow(row.kind, row.name, row.description, selected = row.selected) {
                sheet.stopAllExcept(this)
                if (!row.selected) select(row.route)
                sheet.close()
            }
        }
        when {
            search == UpnpSearch.RUNNING -> SearchingDots()
            rows.isEmpty() -> EmptyRow()
            search == UpnpSearch.DONE -> SearchingDots(visible = false)
        }
    }

    // Closing the sheet ends its search, and the system then unbinds the renderers' provider when it has no session
    // yet, losing the cast halfway. So the search goes on until the route is selected, or the pick has failed.
    @SuppressLint("RestrictedApi")
    private fun select(route: MediaRouter.RouteInfo) {
        if (UpnpRouteServices.throughSystem) {
            // Between renderers the cast itself moves. AndroidX never clears its pending pick for that, so after a move
            // in the system switcher select() could take the same renderer for already picked and do nothing.
            if (route.isUpnp && router.selectedRoute.isUpnp) {
                router.transferToRoute(route)
                return
            }
            val handler = Handler(Looper.getMainLooper())
            val hold = object : MediaRouter.Callback() {
                override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) {
                    handler.post { router.removeCallback(this) }
                }
            }
            router.addCallback(Flavors.routeSelector(), hold,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
            handler.postDelayed({ router.removeCallback(hold) }, SELECT_TIMEOUT_MS)
        }
        route.select()
    }

    @Composable
    private fun rememberRoutes(): List<RouteRow> {
        val selector = remember { Flavors.routeSelector() }
        var rows by remember { mutableStateOf(emptyList<RouteRow>()) }
        DisposableEffect(router) {
            fun refresh() {
                rows = router.routes
                    .filter { !it.playsOnThisDevice && it.isEnabled && it.matchesSelector(selector) }
                    .map { RouteRow(it, it.kind(), it.name, it.description.takeIf { _ -> it.isUpnp }, router.plays(it)) }
            }
            val callback = routeChanges(::refresh)
            router.addCallback(selector, callback,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
            refresh()
            onDispose { router.removeCallback(callback) }
        }
        if (UpnpRouteServices.throughSystem) KeepSearching(selector)
        return rows
    }
}

// AndroidX turns an active search passive after 30 seconds, and Samsung then drops the renderers from an open sheet.
// This keeps it active for Android. The provider has a limit of its own and sends no more search packets by then.
@Composable
private fun KeepSearching(selector: MediaRouteSelector) {
    val router = MediaRouter.getInstance(LocalContext.current)
    val search = remember { object : MediaRouter.Callback() {} }
    DisposableEffect(search) { onDispose { router.removeCallback(search) } }
    LaunchedEffect(search) {
        while (true) {
            router.addCallback(selector, search,
                MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
            delay(SEARCH_RENEWAL_MS)
        }
    }
}

private const val SELECT_TIMEOUT_MS = 10_000L

private const val SEARCH_RENEWAL_MS = 25_000L

private enum class UpnpSearch { NONE, RUNNING, DONE }

@Composable
private fun rememberUpnpSearch(): UpnpSearch {
    val atOpen = remember { UpnpRouteProvider.roundsLanded.value }
    val landed by UpnpRouteProvider.roundsLanded.collectAsState()
    return when {
        atOpen == null -> UpnpSearch.NONE
        landed == atOpen -> UpnpSearch.RUNNING
        else -> UpnpSearch.DONE
    }
}

private data class RouteRow(
    val route: MediaRouter.RouteInfo,
    val kind: DeviceKind,
    val name: String,
    val description: String?,
    val selected: Boolean,
)

private val MediaRouter.RouteInfo.isUpnp: Boolean
    get() = supportsControlCategory(UpnpRouteProvider.CATEGORY_UPNP)

// A route offered through the system is selected as the only member of a group, and isSelected is false for a member.
@SuppressLint("RestrictedApi")
private fun MediaRouter.plays(route: MediaRouter.RouteInfo): Boolean =
    route.isSelected || route in selectedRoute.selectedRoutesInGroup

private fun MediaRouter.RouteInfo.kind(): DeviceKind = routeKind(isUpnp, deviceType)

private fun routeChanges(onChange: () -> Unit) = object : MediaRouter.Callback() {
    override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = onChange()
    override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = onChange()
    override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = onChange()
    override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = onChange()
    override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = onChange()
}
