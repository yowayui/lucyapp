package tachiyomi.core.common.util.lang

import kotlinx.coroutines.suspendCancellableCoroutine
import rx.Observable
import rx.Subscriber
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun <T> Observable<T>.awaitSingle(): T = suspendCancellableCoroutine { cont ->
    val sub = object : Subscriber<T>() {
        var value: T? = null
        var seenValue = false

        override fun onNext(t: T) {
            value = t
            seenValue = true
        }

        override fun onError(e: Throwable) {
            cont.resumeWithException(e)
        }

        override fun onCompleted() {
            if (seenValue) {
                @Suppress("UNCHECKED_CAST")
                cont.resume(value as T)
            } else {
                cont.resumeWithException(NoSuchElementException("Observable completed without value"))
            }
        }
    }
    cont.invokeOnCancellation { sub.unsubscribe() }
    this.subscribe(sub)
}
