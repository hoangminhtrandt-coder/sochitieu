package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.platform.LocalPlatformServices
import com.example.ui.theme.EmeraldPrimary

/**
 * Returns a callback that clears Compose focus and forces the platform soft keyboard to hide
 * (including UIKit responders inside iOS ModalBottomSheets and Dialogs).
 */
@Composable
fun rememberKeyboardDismisser(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val platformServices = LocalPlatformServices.current
    return {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        platformServices.hideSystemKeyboard()
    }
}

/**
 * Dismisses the active keyboard when tapping non-interactive whitespace inside forms and dialogs.
 */
fun Modifier.dismissKeyboardOnTap(onDismissKeyboard: () -> Unit): Modifier =
    this.pointerInput(onDismissKeyboard) {
        detectTapGestures(onTap = { onDismissKeyboard() })
    }

@Composable
fun KeyboardDoneTrailingButton(
    visible: Boolean,
    onDismissKeyboard: () -> Unit
) {
    if (visible) {
        IconButton(onClick = onDismissKeyboard) {
            Icon(
                imageVector = Icons.Default.KeyboardHide,
                contentDescription = "Ẩn bàn phím",
                tint = EmeraldPrimary
            )
        }
    }
}

@Composable
fun KeyboardDismissBar(
    visible: Boolean,
    onDismissKeyboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            onClick = onDismissKeyboard,
            shape = RoundedCornerShape(20.dp),
            color = EmeraldPrimary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardHide,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Xong / Ẩn bàn phím",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = EmeraldPrimary
                )
            }
        }
    }
}
