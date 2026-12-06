package com.streambd.iptv.data.api
import com.streambd.iptv.data.models.LiveCategoryResponse
import okhttp3.Interceptor
import okhttp3.Response
class FakeApi {
    var onCategories: suspend () -> List<LiveCategoryResponse> = { emptyList() }
    suspend fun getLiveCategories(url: String): List<LiveCategoryResponse> = onCategories()
}
object RetrofitClient { val apiService = FakeApi() }
class DecryptionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())
}
