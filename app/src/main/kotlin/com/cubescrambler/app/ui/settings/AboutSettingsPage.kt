package com.cubescrambler.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.BuildConfig
import com.cubescrambler.app.R
import com.cubescrambler.app.ui.components.SettingLabelAndSubtitle
import kotlinx.coroutines.launch

private const val GITHUB_REPO_URL = "https://github.com/denversc/cube-scrambler-android"
private const val WEB_APP_URL = "https://denversc.github.io/cube-scrambler/"
private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

private val ABOUT_ICON_SIZE = 72.dp
private val ABOUT_ICON_FOREGROUND_SIZE = 100.dp
private val ABOUT_ICON_SHAPE = RoundedCornerShape(18.dp)

@Composable
internal fun AboutSettingsPage(
  innerPadding: PaddingValues,
  onLinkCopied: () -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier.size(ABOUT_ICON_SIZE)
            .clip(ABOUT_ICON_SHAPE)
            .background(colorResource(R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(R.mipmap.ic_launcher_foreground),
          contentDescription = null,
          modifier = Modifier.requiredSize(ABOUT_ICON_FOREGROUND_SIZE),
        )
      }
      Spacer(modifier = Modifier.size(6.dp))
      Text(
        text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = BuildConfig.BUILD_TIME_UTC,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(SettingsTestTags.BUILD_TIME_LABEL),
      )
    }
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      AboutLinkRow(
        iconPainter = painterResource(R.drawable.ic_github_mark),
        title = stringResource(R.string.settings_about_github_title),
        subtitle = stringResource(R.string.settings_about_github_subtitle),
        url = GITHUB_REPO_URL,
        testTag = SettingsTestTags.GITHUB_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
      AboutLinkRow(
        iconPainter = rememberVectorPainter(Icons.Rounded.Language),
        title = stringResource(R.string.settings_about_web_title),
        subtitle = stringResource(R.string.settings_about_web_subtitle),
        url = WEB_APP_URL,
        testTag = SettingsTestTags.WEB_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
      AboutLinkRow(
        iconPainter = rememberVectorPainter(Icons.Rounded.Gavel),
        title = stringResource(R.string.settings_about_license_title),
        subtitle = stringResource(R.string.settings_about_license_subtitle),
        url = APACHE_LICENSE_URL,
        testTag = SettingsTestTags.LICENSE_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
    }
  }
}

@Composable
private fun AboutLinkRow(
  iconPainter: Painter,
  title: String,
  subtitle: String,
  url: String,
  testTag: String,
  onLinkCopied: () -> Unit,
) {
  val uriHandler = LocalUriHandler.current
  val context = LocalContext.current
  val clipboard = LocalClipboard.current
  val hapticFeedback = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val longClickLabel = stringResource(R.string.settings_about_link_more_options)
  val copyLabel = stringResource(R.string.settings_about_link_copy)
  val shareLabel = stringResource(R.string.settings_about_link_share)
  var menuExpanded by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(MaterialTheme.shapes.small)
          .combinedClickable(
            role = Role.Button,
            onLongClickLabel = longClickLabel,
            onLongClick = {
              hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
              menuExpanded = true
            },
            onClick = {
              try {
                uriHandler.openUri(url)
              } catch (_: IllegalArgumentException) {
                // AndroidUriHandler rethrows ActivityNotFoundException as IllegalArgumentException.
              } catch (_: ActivityNotFoundException) {
                // Ignore when no browser or activity is available to handle the URL.
              }
            },
          )
          .padding(vertical = 8.dp)
          .testTag(testTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        painter = iconPainter,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
      )
      SettingLabelAndSubtitle(
        label = title,
        subtitle = subtitle,
        modifier = Modifier.weight(1f),
      )
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
    ) {
      DropdownMenuItem(
        text = { Text(text = copyLabel) },
        leadingIcon = { Icon(imageVector = Icons.Rounded.ContentCopy, contentDescription = null) },
        onClick = {
          menuExpanded = false
          coroutineScope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(title, url)))
            onLinkCopied()
          }
        },
        modifier = Modifier.testTag(SettingsTestTags.LINK_MENU_COPY),
      )
      DropdownMenuItem(
        text = { Text(text = shareLabel) },
        leadingIcon = { Icon(imageVector = Icons.Rounded.Share, contentDescription = null) },
        onClick = {
          menuExpanded = false
          val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, url)
            }
          try {
            context.startActivity(Intent.createChooser(shareIntent, shareLabel))
          } catch (_: ActivityNotFoundException) {
            // Ignore when no activity is available to handle sharing.
          }
        },
        modifier = Modifier.testTag(SettingsTestTags.LINK_MENU_SHARE),
      )
    }
  }
}
