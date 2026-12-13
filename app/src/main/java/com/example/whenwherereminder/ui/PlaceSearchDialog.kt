package com.example.whenwherereminder.ui

import android.location.Address
import android.location.Geocoder
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.whenwherereminder.R
import com.google.android.gms.maps.model.LatLng
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout

@Composable
internal fun PlaceSearchDialog(onDismiss: () -> Unit, onSelect: (LatLng) -> Unit) {
    val context = LocalContext.current
    val available = remember { Geocoder.isPresent() }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var results by remember { mutableStateOf(emptyList<PlaceMatch>()) }

    fun search() {
        val term = query.trim()
        if (!available || busy || term.isEmpty()) return
        busy = true
        message = null
        results = emptyList()
        focus.clearFocus()
        scope.launch {
            try {
                results = withTimeout(12_000) { Geocoder(context).findPlaces(term) }
                if (results.isEmpty()) message = R.string.place_search_empty
            } catch (_: TimeoutCancellationException) {
                message = R.string.place_search_failed
            } catch (_: IOException) {
                message = R.string.place_search_failed
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.place_search_open)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (available) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            results = emptyList()
                            message = null
                        },
                        label = { Text(stringResource(R.string.place_search_query)) },
                        singleLine = true,
                        enabled = !busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                    )
                    if (busy) Text(stringResource(R.string.place_search_busy))
                    message?.let { Text(stringResource(it)) }
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        for (result in results) {
                            TextButton(onClick = { onSelect(result.point) }) {
                                Column {
                                    Text(result.label)
                                    if (result.address.isNotBlank() && result.address != result.label) {
                                        Text(result.address)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(stringResource(R.string.place_search_unavailable))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::search, enabled = available && !busy && query.isNotBlank()) {
                Text(stringResource(R.string.place_search_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private data class PlaceMatch(val label: String, val address: String, val point: LatLng)

@Suppress("DEPRECATION")
private suspend fun Geocoder.findPlaces(term: String): List<PlaceMatch> {
    val addresses = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine<List<Address>> { continuation ->
            getFromLocationName(term, 5, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) = continuation.resume(addresses)
                override fun onError(errorMessage: String?) =
                    continuation.resumeWithException(IOException("Geocoder lookup failed"))
            })
        }
    } else {
        runInterruptible(Dispatchers.IO) { getFromLocationName(term, 5).orEmpty() }
    }
    return addresses.mapNotNull { result ->
        if (!result.hasLatitude() || !result.hasLongitude()) return@mapNotNull null
        if (result.latitude !in -90.0..90.0 || result.longitude !in -180.0..180.0) return@mapNotNull null
        val address = result.getAddressLine(0).orEmpty()
        val label = result.featureName?.takeIf { it.isNotBlank() } ?: address.ifBlank { term }
        PlaceMatch(label, address, LatLng(result.latitude, result.longitude))
    }.distinctBy { it.point }
}
