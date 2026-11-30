package com.qiblio.app.ui.platform

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import com.qiblio.app.R
import com.qiblio.app.data.catalog.ContributorCatalog
import com.qiblio.app.data.catalog.ContributorGroup
import com.qiblio.app.ui.components.InfoBanner
import com.qiblio.app.ui.components.SectionTitle
import com.qiblio.app.ui.components.SmallCaption

@Composable
private fun groupLabel(group: ContributorGroup): String = when (group) {
    ContributorGroup.DATA -> stringResource(R.string.contrib_group_data)
    ContributorGroup.CONTENT -> stringResource(R.string.contrib_group_content)
    ContributorGroup.TAFSIR_TRANSLATION -> stringResource(R.string.contrib_group_translation)
    ContributorGroup.MAP -> stringResource(R.string.contrib_group_map)
    ContributorGroup.LIBRARY -> stringResource(R.string.contrib_group_library)
    ContributorGroup.IMAGE_AUDIO -> stringResource(R.string.contrib_group_media)
}

/** Providers, licences and attributions. Public information only: no keys, tokens or private endpoints. */
@Composable
fun ContributorsScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    val turkish = LocalConfiguration.current.locales[0]?.language == "tr"
    PlatformScaffold(stringResource(R.string.contributors_title), onBack) {
        item { InfoBanner(stringResource(R.string.contributors_intro)) }
        ContributorGroup.entries.forEach { group ->
            val list = ContributorCatalog.all.filter { it.group == group }
            if (list.isEmpty()) return@forEach
            item(key = "g_$group") { SectionTitle(groupLabel(group)) }
            items(list, key = { "c_${group}_${it.name}" }) { c ->
                WideCard {
                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                    Text(if (turkish) c.serviceTr else c.serviceEn, style = MaterialTheme.typography.bodyMedium)
                    SmallCaption(stringResource(R.string.contrib_license, c.license))
                    SmallCaption(stringResource(R.string.contrib_attribution, c.attribution))
                    c.website?.let { site ->
                        Text(
                            site,
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { runCatching { uri.openUri(site) } },
                        )
                    }
                }
            }
        }
    }
}
