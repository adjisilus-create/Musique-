package com.adjisilus.musiquelegere;

import android.content.Intent;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;

public class LectureService extends MediaSessionService {
    private MediaSession session;

    @Override
    public void onCreate() {
        super.onCreate();
        ExoPlayer player = new ExoPlayer.Builder(this)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build();
        session = new MediaSession.Builder(this, player).setCallback(new MediaSession.Callback() {
            @Override
            public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession s,
                    MediaSession.ControllerInfo c, List<MediaItem> items) {
                List<MediaItem> prets = new ArrayList<>();
                for (MediaItem m : items)
                    prets.add(m.buildUpon().setUri(m.requestMetadata.mediaUri).build());
                return Futures.immediateFuture(prets);
            }
        }).build();
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo c) {
        return session;
    }

    @Override
    public void onTaskRemoved(Intent i) {
        if (session != null && !session.getPlayer().getPlayWhenReady()) stopSelf();
    }

    @Override
    public void onDestroy() {
        session.getPlayer().release();
        session.release();
        session = null;
        super.onDestroy();
    }
}
