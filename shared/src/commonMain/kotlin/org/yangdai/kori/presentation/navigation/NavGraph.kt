package org.yangdai.kori.presentation.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

internal val navStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Screen.Main::class, Screen.Main.serializer())
            subclass(Screen.Note::class, Screen.Note.serializer())
            subclass(Screen.Template::class, Screen.Template.serializer())
            subclass(Screen.File::class, Screen.File.serializer())
            subclass(Screen.Settings::class, Screen.Settings.serializer())
            subclass(Screen.Folders::class, Screen.Folders.serializer())
        }
    }
}

fun createAppBackStack(): NavBackStack<NavKey> = NavBackStack(Screen.Main)
