package app.delta.ui

import kotlinx.coroutines.flow.MutableStateFlow

/** Texto recebido pelo "Compartilhar > Delta" de outro app, esperando ser salvo. */
object ShareInbox {
    val pending = MutableStateFlow<String?>(null)
}
