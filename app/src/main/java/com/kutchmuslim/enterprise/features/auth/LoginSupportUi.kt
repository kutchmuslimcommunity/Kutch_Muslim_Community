package com.kutchmuslim.enterprise.features.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val Brand = Color(0xFF3F51B5)
private val DeepPurple = Color(0xFF5E35B1)
private val White = Color.White

/** UI-only support dialog; clipboard, dialer and email actions belong to KmcLoginScreen. */
@Composable
internal fun LoginSupportUi(
    isGujarati: Boolean,
    supportEmail: String,
    supportPhone: String,
    onEmail: () -> Unit,
    onCall: () -> Unit,
    onCopy: (String) -> Unit,
    onActivate: () -> Unit,
    onDismiss: () -> Unit
) {
    val supportTitle = if (isGujarati) "લોગિન સહાય" else "Login Support"
    val helpDescription = if (isGujarati) {
        "લોગિન કરવામાં મુશ્કેલી હોય તો ઈમેલ અથવા ફોન દ્વારા સંપર્ક કરો."
    } else {
        "Having difficulty signing in? Contact us by email or phone."
    }
    val emailLabel = if (isGujarati) "ઈમેલ સરનામું" else "Email address"
    val phoneLabel = if (isGujarati) "સંપર્ક નંબર" else "Contact number"
    val emailAction = if (isGujarati) "ઈમેલ કરો" else "Email"
    val callAction = if (isGujarati) "કૉલ કરો" else "Call"
    val copyAction = if (isGujarati) "કૉપી" else "Copy"
    val closeLabel = if (isGujarati) "બંધ કરો" else "Close"
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFFF8FAFF),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Premium header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Brand, DeepPurple)
                            )
                        )
                        .padding(horizontal = 22.dp, vertical = 25.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.size(62.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "✉",
                                    fontSize = 30.sp,
                                    color = White
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = supportTitle,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = helpDescription,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = White.copy(alpha = 0.90f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Email card
                    Surface(
                        color = White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            Color(0xFFE5E9F6)
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color(0xFFEEF1FF),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "@",
                                            color = Brand,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = emailLabel,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF242B43),
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = supportEmail,
                                        color = Color(0xFF515A73),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onEmail,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Brand,
                                        contentColor = White
                                    ),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(emailAction)
                                }
                                OutlinedButton(
                                    onClick = { onCopy(supportEmail) },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, Brand),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(copyAction, color = Brand)
                                }
                            }
                        }
                    }

                    // Phone card
                    Surface(
                        color = White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            Color(0xFFE5E9F6)
                        ),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color(0xFFEAF7F2),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "☎",
                                            color = Color(0xFF16805D),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 23.sp
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = phoneLabel,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF242B43),
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = "+91 99255 00914",
                                        color = Color(0xFF515A73),
                                        fontSize = 15.sp
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onCall,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Brand,
                                        contentColor = White
                                    ),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(callAction)
                                }
                                OutlinedButton(
                                    onClick = { onCopy(supportPhone) },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, Brand),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text(copyAction, color = Brand)
                                }
                            }
                        }
                    }

                    // Keep the approved login layout unchanged: activation
                    // lives inside the existing Help dialogue.
                    Button(
                        onClick = {
                            onActivate()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Brand)
                    ) {
                        Text(if (isGujarati) "પ્રથમ વખત ખાતું સક્રિય કરો" else "First time? Activate your account")
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = closeLabel,
                            color = Color(0xFF515A73),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
