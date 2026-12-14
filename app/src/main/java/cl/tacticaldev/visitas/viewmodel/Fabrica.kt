package cl.tacticaldev.visitas.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

// Fábrica genérica: Android crea los ViewModel por su cuenta y solo sabe
// construir los que no reciben parámetros. Con esto se le indica cómo
// crear uno que recibe repositorios (sin Hilt).
fun <VM : ViewModel> fabrica(crear: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = crear() as T
    }
