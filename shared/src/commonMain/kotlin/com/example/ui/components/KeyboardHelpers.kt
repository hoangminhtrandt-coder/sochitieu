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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.unit.dp
import com.example.platform.LocalPlatformServices
import com.example.platform.createPlatformImeOptions
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Returns a stable callback that clears Compose focus and forces the platform soft keyboard to hide
 * (including UIKit responders inside iOS ModalBottomSheets and Dialogs).
 */
@Composable
fun rememberKeyboardDismisser(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val platformServices = LocalPlatformServices.current
    return remember(focusManager, keyboardController, platformServices) {
        {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            platformServices.hideSystemKeyboard()
        }
    }
}

/**
 * Provides platform-specific IME options (e.g. a native iOS "Xong" accessory toolbar above all keyboards).
 */
@Composable
fun rememberPlatformImeOptions(
    onDismissKeyboard: () -> Unit = rememberKeyboardDismisser()
): PlatformImeOptions? {
    val latestDismiss by rememberUpdatedState(onDismissKeyboard)
    return remember {
        createPlatformImeOptions { latestDismiss() }
    }
}

/**
 * Dismisses the active keyboard and lets UIKit finish resigning first responder before mutating overlays
 * (closing/opening Dialogs, DatePickerDialogs, ModalBottomSheets, or native iOS controllers).
 */
@Composable
fun rememberDismissAndRun(
    onDismissKeyboard: () -> Unit = rememberKeyboardDismisser()
): (action: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val latestDismiss by rememberUpdatedState(onDismissKeyboard)
    return remember(scope) {
        { action ->
            latestDismiss()
            scope.launch {
                delay(90)
                latestDismiss()
                action()
            }
        }
    }
}

/**
 * Ensures the soft keyboard is resigned whenever the enclosing sheet or dialog leaves composition.
 */
@Composable
fun KeyboardAutoDismissEffect(
    onDismissKeyboard: () -> Unit = rememberKeyboardDismisser()
) {
    val latestDismiss by rememberUpdatedState(onDismissKeyboard)
    DisposableEffect(Unit) {
        onDispose {
            latestDismiss()
        }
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
