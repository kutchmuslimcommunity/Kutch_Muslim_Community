package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Pure rendering; never directly reads Firebase Storage or Auth. */
@Composable
internal fun PrivateProfileThumbnailUi(
    image: Bitmap?, expanded: Boolean, gu: Boolean,
    onOpen: () -> Unit, onClose: () -> Unit
) {
    if (image != null) {
        Image(image.asImageBitmap(), contentDescription = "Additional photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(76.dp).clickable(onClick = onOpen))
    } else {
        Surface(modifier = Modifier.size(76.dp), color = Bg,
            shape = RoundedCornerShape(10.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("📷", fontSize = 25.sp) }
        }
    }
    if (expanded && image != null) {
        Dialog(onDismissRequest = onClose) {
            Surface(color = White, shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(image.asImageBitmap(), contentDescription = "Full photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp))
                    TextButton(onClick = onClose) {
                        Text(if (gu) "બંધ કરો" else "Close", color = Blue)
                    }
                }
            }
        }
    }
}
