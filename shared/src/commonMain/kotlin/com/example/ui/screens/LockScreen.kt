package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.platform.rememberBiometricAuthenticator
import com.example.ui.theme.EmeraldDark

@Composable
fun LockScreen(
    isBiometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val biometricAuth = rememberBiometricAuthenticator()
    var pinCode by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (isBiometricEnabled && biometricAuth.canAuthenticateWithBiometrics()) {
            biometricAuth.promptBiometric(
                onSuccess = onUnlocked,
                onError = { err -> errorMessage = err }
            )
        }
    }

    LaunchedEffect(pinCode) {
        if (pinCode.length == 4) {
            if (onVerifyPin(pinCode)) {
                onUnlocked()
            } else {
                errorMessage = "Mã PIN không chính xác. Vui lòng thử lại."
                pinCode = ""
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(EmeraldDark, Color(0xFF064E3B), Color(0xFF022C22))
                )
            )
            .testTag("app_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        val isCompactScreen = maxHeight < 640.dp || maxWidth < 340.dp
        val keySize = if (isCompactScreen) 58.dp else 68.dp
        val rowSpacing = if (isCompactScreen) 18.dp else 24.dp
        val colSpacing = if (isCompactScreen) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier.size(if (isCompactScreen) 60.dp else 72.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.15f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Khóa ứng dụng",
                        tint = Color.White,
                        modifier = Modifier.size(if (isCompactScreen) 30.dp else 36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Sổ Chi Tiêu",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Nhập mã PIN hoặc dùng vân tay / Face ID để mở khóa",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 4) {
                    val isFilled = i < pinCode.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (isFilled) Color.White else Color.White.copy(alpha = 0.3f))
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = errorMessage!!,
                    color = Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactScreen) 24.dp else 32.dp))

            val keypad = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(colSpacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (row in keypad) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(rowSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (key in row) {
                            Surface(
                                modifier = Modifier
                                    .size(keySize)
                                    .clip(CircleShape)
                                    .clickable {
                                        when (key) {
                                            "DEL" -> {
                                                if (pinCode.isNotEmpty()) pinCode = pinCode.dropLast(1)
                                            }
                                            "BIO" -> {
                                                if (biometricAuth.canAuthenticateWithBiometrics()) {
                                                    biometricAuth.promptBiometric(
                                                        onSuccess = onUnlocked,
                                                        onError = { err -> errorMessage = err }
                                                    )
                                                } else {
                                                    errorMessage = "Sinh trắc học chưa sẵn sàng trên thiết bị này."
                                                }
                                            }
                                            else -> {
                                                if (pinCode.length < 4) {
                                                    pinCode += key
                                                    errorMessage = null
                                                }
                                            }
                                        }
                                    },
                                shape = CircleShape,
                                color = if (key == "BIO" || key == "DEL") Color.White.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.2f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "BIO" -> Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = "Sinh trắc học",
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        "DEL" -> Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Xóa",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        else -> Text(
                                            text = key,
                                            fontSize = if (isCompactScreen) 21.sp else 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
