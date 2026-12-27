package com.kutchmuslim.enterprise.app.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.kutchmuslim.enterprise.core.database.CachedPublicUpdate
import com.kutchmuslim.enterprise.core.database.KmcDatabase
import com.kutchmuslim.enterprise.core.database.PublicUpdatesCache

import com.kutchmuslim.enterprise.core.designsystem.KutchPrimaryButton
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR

import com.kutchmuslim.enterprise.core.sync.CloudSyncStatus
import com.kutchmuslim.enterprise.core.sync.FirestorePublicUpdatesSync

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun OfflineCacheDemoSection() {

    val context = LocalContext.current
    val appContext = context.applicationContext

    val cache = remember(appContext) {
        PublicUpdatesCache(
            KmcDatabase.getInstance(appContext).publicUpdateDao()
        )
    }

    val updatesFlow = remember(cache) {
        cache.observeLatest(limit = 100)
    }

    val updates by updatesFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    val cloudSync = remember(cache) {
        FirestorePublicUpdatesSync(cache)
    }

    val syncFlow = remember(cloudSync) {
        cloudSync.observeStatus()
    }

    val syncStatus by syncFlow.collectAsStateWithLifecycle(
        initialValue = CloudSyncStatus.CONNECTING
    )

    val demoUpdates = updates.filter {
        it.id.startsWith("demo-")
    }

    val cloudUpdates = updates.filter {
        it.id.startsWith("cloud-")
    }

    val scope = rememberCoroutineScope()

    var saving by remember {
        mutableStateOf(false)
    }

    var hasError by remember {
        mutableStateOf(false)
    }

    val sampleTitle = kmcStringResource(
        LocalizedR.string.kmc_cache_sample_title
    )

    val sampleSummary = kmcStringResource(
        LocalizedR.string.kmc_cache_sample_summary
    )

    val updatedPrefix = kmcStringResource(
        LocalizedR.string.kmc_cache_updated_prefix
    )

    fun saveRecord(record: CachedPublicUpdate) {

        if (saving) return

        saving = true
        hasError = false

        scope.launch {
            try {
                cache.saveUpdates(listOf(record))

            } catch (cancel: CancellationException) {
                throw cancel

            } catch (_: Exception) {
                hasError = true

            } finally {
                saving = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        HorizontalDivider()

        Text(
            text = kmcStringResource(
                LocalizedR.string.kmc_cache_demo_title
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = kmcStringResource(
                LocalizedR.string.kmc_cache_demo_description
            ),
            style = MaterialTheme.typography.bodyMedium
        )

        // FIREBASE SYNC STATUS

        Text(
            text = kmcStringResource(
                LocalizedR.string.kmc_cloud_section_title
            ),
            style = MaterialTheme.typography.titleMedium
        )

        val statusText = when (syncStatus) {

            CloudSyncStatus.SIGN_IN_REQUIRED ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_signin
                )

            CloudSyncStatus.CONNECTING ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_connecting
                )

            CloudSyncStatus.CACHED ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_cached
                )

            CloudSyncStatus.LIVE ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_live
                )

            CloudSyncStatus.PERMISSION_DENIED ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_denied
                )

            CloudSyncStatus.ERROR ->
                kmcStringResource(
                    LocalizedR.string.kmc_cloud_error
                )
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (
                syncStatus == CloudSyncStatus.ERROR ||
                syncStatus == CloudSyncStatus.PERMISSION_DENIED
            ) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        if (
            syncStatus != CloudSyncStatus.SIGN_IN_REQUIRED &&
            syncStatus != CloudSyncStatus.PERMISSION_DENIED
        ) {

            Text(
                text = kmcStringResource(
                    LocalizedR.string.kmc_cloud_count,
                    cloudUpdates.size
                )
            )

            if (cloudUpdates.isEmpty()) {

                Text(
                    text = kmcStringResource(
                        LocalizedR.string.kmc_cloud_empty
                    )
                )

            } else {

                cloudUpdates.take(5).forEach { update ->

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {

                        Text(
                            text = update.title,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            text = update.summary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    HorizontalDivider()
                }
            }
        }

        HorizontalDivider()

        // EXISTING LOCAL OFFLINE DEMO

        Text(
            text = kmcStringResource(
                LocalizedR.string.kmc_cache_count,
                demoUpdates.size
            ),
            style = MaterialTheme.typography.titleMedium
        )

        KutchPrimaryButton(
            text = kmcStringResource(
                LocalizedR.string.kmc_cache_add
            ),
            onClick = {

                val now = System.currentTimeMillis()

                val record = CachedPublicUpdate(
                    id = "demo-${UUID.randomUUID()}",
                    title = "$sampleTitle ${demoUpdates.size + 1}",
                    summary = sampleSummary,
                    publishedAtMillis = now,
                    refreshedAtMillis = now
                )

                saveRecord(record)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving
        )

        KutchPrimaryButton(
            text = kmcStringResource(
                LocalizedR.string.kmc_cache_update
            ),
            onClick = {

                val latest = demoUpdates.firstOrNull()

                if (latest != null) {

                    val now = System.currentTimeMillis()

                    val time = SimpleDateFormat(
                        "HH:mm:ss",
                        Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build()
                    ).format(Date(now))

                    saveRecord(
                        latest.copy(
                            summary = "$updatedPrefix $time",
                            refreshedAtMillis = now
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving && demoUpdates.isNotEmpty()
        )

        if (hasError) {
            Text(
                text = kmcStringResource(
                    LocalizedR.string.kmc_cache_error
                ),
                color = MaterialTheme.colorScheme.error
            )
        }

        if (demoUpdates.isEmpty()) {

            Text(
                text = kmcStringResource(
                    LocalizedR.string.kmc_cache_empty
                )
            )

        } else {

            demoUpdates.take(5).forEach { update ->

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {

                    Text(
                        text = update.title,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = update.summary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                HorizontalDivider()
            }
        }
    }
}