package com.maxrave.domain.extension

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

// Vendored from SimpMusic's core/domain AllExt.kt (GPL-3.0) — the single
// extension the streaming engine imports.
fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
