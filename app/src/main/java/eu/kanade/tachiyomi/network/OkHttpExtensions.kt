package eu.kanade.tachiyomi.network

import eu.kanade.tachiyomi.util.asJsoup
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import rx.Observable
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun Call.await(): Response {
    return suspendCancellableCoroutine { continuation ->
        enqueue(
            object : Callback {
                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(response)
                }

                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isCancelled) return
                    continuation.resumeWithException(e)
                }
            }
        )
        continuation.invokeOnCancellation {
            try {
                cancel()
            } catch (_: Throwable) {
            }
        }
    }
}

suspend fun Call.awaitSuccess(): Response {
    val response = await()
    if (!response.isSuccessful) {
        response.close()
        throw HttpException(response.code)
    }
    return response
}

fun Call.asObservable(): Observable<Response> {
    return Observable.create { subscriber ->
        try {
            val response = execute()
            subscriber.onNext(response)
            subscriber.onCompleted()
        } catch (e: Throwable) {
            subscriber.onError(e)
        }
    }
}

fun Call.asObservableSuccess(): Observable<Response> {
    return Observable.create { subscriber ->
        try {
            val response = execute()
            if (!response.isSuccessful) {
                response.close()
                subscriber.onError(HttpException(response.code))
            } else {
                subscriber.onNext(response)
                subscriber.onCompleted()
            }
        } catch (e: Throwable) {
            subscriber.onError(e)
        }
    }
}

fun OkHttpClient.newCachelessCallWithProgress(
    request: Request,
    listener: ProgressListener,
    existingSize: Long = 0L
): Call {
    val progressClient = newBuilder()
        .cache(null)
        .addNetworkInterceptor { chain ->
            val original = chain.proceed(chain.request())
            original.newBuilder()
                .body(ProgressResponseBody(original.body!!, listener, existingSize))
                .build()
        }
        .build()
    return progressClient.newCall(request)
}
