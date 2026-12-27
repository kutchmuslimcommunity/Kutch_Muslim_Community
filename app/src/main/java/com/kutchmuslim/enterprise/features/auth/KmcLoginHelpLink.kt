package com.kutchmuslim.enterprise.features.auth

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LocalizedR

private const val SUPPORT_EMAIL =
    "kutchmuslimcommunity@gmail.com"

private const val SUPPORT_MOBILE =
    "+919925500914"

private val HelpBlue = Color(0xFF283593)
private val HelpText = Color(0xFF212121)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KmcLoginHelpLink(
    memberId: String,
    modifier: Modifier = Modifier
) {
    var showHelp by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current

    val copyLabel = kmcStringResource(
        LocalizedR.string.kmc_login_help_copy
    )

    val copiedMessage = kmcStringResource(
        LocalizedR.string.kmc_login_help_copied
    )

    val unavailableMessage = kmcStringResource(
        LocalizedR.string.kmc_login_help_unavailable
    )

    fun copy(value: String) {
        val clipboard = context.getSystemService(
            Context.CLIPBOARD_SERVICE
        ) as ClipboardManager

        clipboard.setPrimaryClip(
            ClipData.newPlainText(
                "KMC Login Support",
                value
            )
        )

        Toast.makeText(
            context,
            copiedMessage,
            Toast.LENGTH_SHORT
        ).show()
    }

    fun openIntent(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                unavailableMessage,
                Toast.LENGTH_SHORT
            ).show()
        } catch (_: SecurityException) {
            Toast.makeText(
                context,
                unavailableMessage,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openEmail() {
        val validMemberId = memberId
            .filter { it in '0'..'9' }
            .take(8)

        val body = buildString {
            append("Hello Kutch Muslim Community Support,")
            append("\n\n")
            append("I am having trouble logging in.")
            append("\n")

            if (validMemberId.isNotEmpty()) {
                append("Member ID: ")
                append(validMemberId)
                append("\n")
            }

            append("\nPlease assist me.")
        }

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$SUPPORT_EMAIL")
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Kutch Muslim Community - Login Help"
            )
            putExtra(Intent.EXTRA_TEXT, body)
        }

        openIntent(intent)
    }

    fun openDialer() {
        val intent = Intent(
            Intent.ACTION_DIAL,
            Uri.parse("tel:$SUPPORT_MOBILE")
        )

        openIntent(intent)
    }

    TextButton(
        onClick = { showHelp = true },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = kmcStringResource(
                LocalizedR.string.kmc_login_help_link
            ),
            color = HelpBlue,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }

    if (showHelp) {
        ModalBottomSheet(
            onDismissRequest = { showHelp = false },
            containerColor = Color.White,
            contentColor = HelpText
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        bottom = 30.dp
                    ),
                verticalArrangement =
                    Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = kmcStringResource(
                        LocalizedR.string.kmc_login_help_title
                    ),
                    color = HelpBlue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = kmcStringResource(
                        LocalizedR.string.kmc_login_help_description
                    ),
                    color = HelpText,
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = kmcStringResource(
                        LocalizedR.string.kmc_login_help_email_label
                    ),
                    color = HelpText,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = ::openEmail,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = SUPPORT_EMAIL,
                            color = HelpBlue,
                            textAlign = TextAlign.Start
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = { copy(SUPPORT_EMAIL) }
                    ) {
                        Text(
                            text = copyLabel,
                            color = HelpBlue
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = kmcStringResource(
                        LocalizedR.string.kmc_login_help_phone_label
                    ),
                    color = HelpText,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = ::openDialer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "+91 99255 00914",
                            color = HelpBlue
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = { copy(SUPPORT_MOBILE) }
                    ) {
                        Text(
                            text = copyLabel,
                            color = HelpBlue
                        )
                    }
                }

                TextButton(
                    onClick = { showHelp = false },
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                ) {
                    Text(
                        text = kmcStringResource(
                            LocalizedR.string.kmc_login_help_close
                        ),
                        color = HelpBlue
                    )
                }
            }
        }
    }
}