package com.kaiec.stickerapp.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kaiec.stickerapp.R

/** Small "about" sheet: app version and the way to the open-source licenses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var licenses by remember { mutableStateOf(false) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    if (licenses) LicensesDialog { licenses = false }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Snipp.Surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 30.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("sdigga", style = TextStyle(fontFamily = Display, fontSize = 34.sp, brush = Snipp.brandWide))
                Text(" ✂️", fontSize = 22.sp)
            }
            Text(stringResource(R.string.version, version), color = Snipp.Muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Snipp.Surface2)
                    .bouncyClick { licenses = true }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Gavel, null, tint = Snipp.Cyan)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.licenses_sub), color = Snipp.Muted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Snipp.Muted)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Snipp.Surface2)
                    .bouncyClick { openUrl(context, PRIVACY_URL) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PrivacyTip, null, tint = Snipp.Pink)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.privacy), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.privacy_sub), color = Snipp.Muted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = Snipp.Muted)
            }
        }
    }
}

private const val PRIVACY_URL = "https://kaiec-games.github.io/sdigga/privacy/"

private fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

private class FontCredit(val name: String, val copyright: String, val license: String, @RawRes val text: Int)

private const val OFL = "SIL Open Font License 1.1"
private const val APACHE = "Apache License 2.0"

private val FONTS = listOf(
    FontCredit("Bangers", "Copyright 2010 The Bangers Project Authors (https://github.com/googlefonts/bangers)", OFL, R.raw.license_ofl),
    FontCredit("Bungee", "Copyright 2023 The Bungee Project Authors (https://github.com/djrrb/Bungee). Bungee is a trademark of The Font Bureau.", OFL, R.raw.license_ofl),
    FontCredit("Fredoka", "Copyright 2016 The Fredoka Project Authors (https://github.com/hafontia/Fredoka-One)", OFL, R.raw.license_ofl),
    FontCredit("Lobster", "Copyright 2010 The Lobster Project Authors (https://github.com/impallari/The-Lobster-Font), with Reserved Font Name \"Lobster\". Lobster is a trademark of Pablo Impallari.", OFL, R.raw.license_ofl),
    FontCredit("Luckiest Guy", "Copyright (c) 2010 by Brian J. Bonislawsky DBA Astigmatic (AOETI). Luckiest Guy is a trademark of Astigmatic (AOETI).", APACHE, R.raw.license_apache2),
    FontCredit("Pacifico", "Copyright 2018 The Pacifico Project Authors (https://github.com/googlefonts/Pacifico)", OFL, R.raw.license_ofl),
    FontCredit("Permanent Marker", "Copyright (c) 2010 by Font Diner, Inc. Permanent Marker is a trademark of Font Diner, Inc.", APACHE, R.raw.license_apache2),
    FontCredit("Press Start 2P", "Copyright 2012 The Press Start 2P Project Authors (cody@zone38.net), with Reserved Font Name \"Press Start 2P\"", OFL, R.raw.license_ofl),
)

/** A library entry from the oss-licenses plugin output (byte range into the licenses file). */
private class LibraryCredit(val name: String, val start: Int, val length: Int)

private fun readRaw(context: Context, @RawRes id: Int): ByteArray =
    context.resources.openRawResource(id).use { it.readBytes() }

/**
 * Libraries collected at build time by the oss-licenses Gradle plugin (release builds; debug builds
 * only contain a placeholder entry). Duplicate names are merged.
 */
private fun loadLibraries(context: Context): List<LibraryCredit> =
    runCatching {
        String(readRaw(context, R.raw.third_party_license_metadata), Charsets.UTF_8).lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val (range, name) = line.split(' ', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                val (s, l) = range.split(':').map { it.toInt() }
                LibraryCredit(name.trim(), s, l)
            }
            .distinctBy { it.name.lowercase() }
            .sortedBy { it.name.lowercase() }
            .toList()
    }.getOrDefault(emptyList())

/** License text for a library; plain license URLs are expanded to the bundled full text where possible. */
private fun libraryText(context: Context, lib: LibraryCredit, all: ByteArray): Pair<String, String> {
    val raw = String(all, lib.start, lib.length.coerceAtMost(all.size - lib.start), Charsets.UTF_8).trim()
    val isUrl = raw.startsWith("http") && !raw.contains('\n')
    return when {
        isUrl && raw.contains("apache.org/licenses/LICENSE-2.0") ->
            APACHE to String(readRaw(context, R.raw.license_apache2), Charsets.UTF_8)
        isUrl && raw.contains("ml-kit/terms") -> "Google ML Kit Terms" to context.getString(R.string.license_mlkit) + "\n$raw"
        isUrl && raw.contains("studio/terms") -> "Android SDK License" to context.getString(R.string.license_sdk) + "\n$raw"
        isUrl -> context.getString(R.string.license) to raw
        raw.contains("Apache License") && raw.contains("Version 2.0") -> APACHE to raw
        raw.contains("MIT License", ignoreCase = true) -> "MIT License" to raw
        else -> context.getString(R.string.license) to raw
    }
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val libraries = remember { loadLibraries(context) }
    val allText = remember { runCatching { readRaw(context, R.raw.third_party_licenses) }.getOrDefault(ByteArray(0)) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Snipp.Bg).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.licenses_intro),
                        color = Snipp.Muted, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                item { SectionTitle(stringResource(R.string.fonts)) }
                items(FONTS) { f ->
                    CreditCard(f.name, f.copyright, f.license) {
                        String(readRaw(context, f.text), Charsets.UTF_8).let { if (f.text == R.raw.license_ofl) f.copyright + "\n\n" + it else it }
                    }
                }
                item { SectionTitle(stringResource(R.string.libraries)) }
                items(libraries) { lib ->
                    val (license, text) = remember(lib) { libraryText(context, lib, allText) }
                    CreditCard(lib.name, null, license) { text }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Snipp.Cyan, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun CreditCard(name: String, copyright: String?, license: String, loadText: () -> String) {
    var open by remember { mutableStateOf(false) }
    val text = remember(open) { if (open) loadText() else "" }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Snipp.Surface)
            .bouncyClick { open = !open }.padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(license, color = Snipp.Yellow, style = MaterialTheme.typography.labelMedium)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, if (open) stringResource(R.string.license_hide) else stringResource(R.string.license_show),
                tint = Snipp.Muted, modifier = Modifier.size(22.dp),
            )
        }
        if (copyright != null) {
            Text(copyright, color = Snipp.Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        if (open) {
            Text(
                text,
                fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 13.sp,
                color = Color.White.copy(alpha = 0.85f), softWrap = false,
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Snipp.Bg).horizontalScroll(rememberScrollState()).padding(10.dp),
            )
        }
    }
}
