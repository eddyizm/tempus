package com.eddyizm.tempus.subsonic.api.bookmarks;

import android.util.Log;

import com.eddyizm.tempus.subsonic.RetrofitClient;
import com.eddyizm.tempus.subsonic.Subsonic;
import com.eddyizm.tempus.subsonic.base.ApiResponse;
import com.eddyizm.tempus.util.OpenSubsonicExtensionsUtil;

import java.io.IOException;
import java.util.List;

import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Call;
import retrofit2.Retrofit;

public class BookmarksClient {
    private static final String TAG = "BookmarksClient";
    private static final int MAX_POST_REDIRECTS = 5;

    private final Subsonic subsonic;
    private final BookmarksService bookmarksService;
    private final BookmarksService formPostService;

    public BookmarksClient(Subsonic subsonic) {
        this.subsonic = subsonic;
        Retrofit retrofit = new RetrofitClient(subsonic).getRetrofit();
        this.bookmarksService = retrofit.create(BookmarksService.class);
        OkHttpClient noRedirects = ((OkHttpClient) retrofit.callFactory()).newBuilder()
                .followRedirects(false)
                .addInterceptor(BookmarksClient::followRedirectsAsPost)
                .build();
        this.formPostService = retrofit.newBuilder().client(noRedirects).build().create(BookmarksService.class);
    }

    private static Response followRedirectsAsPost(Interceptor.Chain chain) throws IOException {
        Request request = chain.request();
        Response response = chain.proceed(request);
        for (int hops = 0; hops < MAX_POST_REDIRECTS && response.isRedirect(); hops++) {
            String location = response.header("Location");
            HttpUrl target = location == null ? null : request.url().resolve(location);
            if (target == null) break;
            response.close();
            request = request.newBuilder().url(target).build();
            response = chain.proceed(request);
        }
        return response;
    }

    public Call<ApiResponse> getPlayQueue() {
        Log.d(TAG, "getPlayQueue()");
        return bookmarksService.getPlayQueue(subsonic.getParams());
    }

    public Call<ApiResponse> savePlayQueue(List<String> ids, String current, long position) {
        Log.d(TAG, "savePlayQueue()");
        if (OpenSubsonicExtensionsUtil.isFormPostExtensionAvailable()) {
            return formPostService.savePlayQueuePost(subsonic.getParams(), ids, current, position);
        }
        return savePlayQueueGet(ids, current, position);
    }

    public Call<ApiResponse> savePlayQueueGet(List<String> ids, String current, long position) {
        return bookmarksService.savePlayQueue(subsonic.getParams(), ids, current, position);
    }

    public Call<ApiResponse> getBookmarks() {
        Log.d(TAG, "getBookmarks()");
        return bookmarksService.getBookmarks(subsonic.getParams());
    }

    public Call<ApiResponse> createBookmark(String id, long positionMs) {
        Log.d(TAG, "createBookmark() id=" + id + " position=" + positionMs);
        return bookmarksService.createBookmark(subsonic.getParams(), id, positionMs);
    }

    public Call<ApiResponse> deleteBookmark(String id) {
        Log.d(TAG, "deleteBookmark() id=" + id);
        return bookmarksService.deleteBookmark(subsonic.getParams(), id);
    }
}
