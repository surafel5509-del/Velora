package com.velora.core.common

/**
 * Result of an operation that can succeed or fail.
 * Repositories return this; ViewModels map it to UI state.
 */
sealed interface VeloraResult<out T> {

    data class Success<T>(val data: T) : VeloraResult<T>

    data class Error(
        val message: String,
        val cause: Throwable? = null,
        val code: String? = null,
    ) : VeloraResult<Nothing>

    data object Loading : VeloraResult<Nothing>
}

/** Transforms the success payload, passing errors and loading through. */
inline fun <T, R> VeloraResult<T>.map(transform: (T) -> R): VeloraResult<R> = when (this) {
    is VeloraResult.Success -> VeloraResult.Success(transform(data))
    is VeloraResult.Error -> this
    VeloraResult.Loading -> VeloraResult.Loading
}

/** Runs [action] on success and returns the original result for chaining. */
inline fun <T> VeloraResult<T>.onSuccess(action: (T) -> Unit): VeloraResult<T> {
    if (this is VeloraResult.Success) action(data)
    return this
}

/** Runs [action] on error and returns the original result for chaining. */
inline fun <T> VeloraResult<T>.onError(action: (VeloraResult.Error) -> Unit): VeloraResult<T> {
    if (this is VeloraResult.Error) action(this)
    return this
}

/** The success payload, or null. */
fun <T> VeloraResult<T>.getOrNull(): T? = (this as? VeloraResult.Success)?.data

/** True while the operation is in flight. */
val <T> VeloraResult<T>.isLoading: Boolean
    get() = this is VeloraResult.Loading
