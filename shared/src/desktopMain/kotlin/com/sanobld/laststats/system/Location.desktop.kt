package com.sanobld.laststats.system

import androidx.compose.runtime.Composable

@Composable
actual fun rememberLocationRequest(onAnswer: (LocationAnswer) -> Unit): (() -> Unit)? = null
