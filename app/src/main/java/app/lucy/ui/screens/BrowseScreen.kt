@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.lucy.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.CatalogueSource

@Composable
fun BrowseScreen(
    onOpenSource: (CatalogueSource) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Browse",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
        )

        ExtensionsListContent(
            onOpenSource = onOpenSource
        )
    }
}
