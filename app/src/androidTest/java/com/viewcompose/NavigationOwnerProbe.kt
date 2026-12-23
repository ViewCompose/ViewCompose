package com.viewcompose

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.viewcompose.navigation.NavHostController
import com.viewcompose.navigation.core.NavEntryId

/**
 * Reads the mounted host on the main thread without composing hidden pages or acquiring owners.
 * The unminified instrumentation target has no public owner enumeration. Keep the private field
 * dependency here and fail on a changed layout rather than interpreting it as an empty store.
 */
internal fun NavHostController.retainedOwners(): Map<NavEntryId, LifecycleOwner> {
    fun Any.requiredField(name: String): Any = checkNotNull(
        javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this),
    ) { "Missing navigation field ${javaClass.name}.$name" }

    val owners = requiredField("binding").requiredField("ownerStore").requiredField("owners") as Map<*, *>
    return owners.entries.associate { (id, owner) -> (id as NavEntryId) to (owner as LifecycleOwner) }
}

internal val LifecycleOwner.retainedStore: ViewModelStore
    get() = (this as ViewModelStoreOwner).viewModelStore
