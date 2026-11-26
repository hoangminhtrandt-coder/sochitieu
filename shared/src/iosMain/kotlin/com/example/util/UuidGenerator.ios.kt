package com.example.util

import platform.Foundation.NSUUID

actual fun randomUuid(): String = NSUUID().UUIDString.lowercase()
