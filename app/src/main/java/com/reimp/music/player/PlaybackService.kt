package com.reimp.music.player

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.reimp.music.data.innertube.InnertubeService
import com.reimp.music.data.innertube.PlayerClient
import okhttp3.Interceptor

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        // Inject client-matched User-Agent / Origin / Referer headers for googlevideo.com streams
        val streamClient = InnertubeService.httpClient.newBuilder()
            .addInterceptor(
                Interceptor { chain ->
                    val original = chain.request()
                    val urlStr = original.url.toString()
                    val builder = original.newBuilder()
                    if (urlStr.contains("googlevideo.com", ignoreCase = true)) {
                        val client = PlayerClient.forStreamUrl(urlStr)
                        client.mediaHeaders().forEach { (k, v) -> builder.header(k, v) }
                    }
                    chain.proceed(builder.build())
                },
            )
            .build()

        // DefaultDataSource wraps OkHttpDataSource so BOTH online YouTube Music streams
        // AND local offline content:// / file:// audio files play seamlessly!
        val httpFactory = OkHttpDataSource.Factory(streamClient)
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
