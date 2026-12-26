package com.adjisilus.musiquelegere;

import android.app.Activity;
import android.content.ComponentName;
import android.content.ContentUris;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private final List<MediaItem> sons = new ArrayList<>();
    private final List<Integer> visibles = new ArrayList<>();
    private ArrayAdapter<Integer> liste;
    private ListenableFuture<MediaController> futur;
    private MediaController lecteur;
    private TextView etat, enCours;
    private Button jouer;
    private SeekBar barreTemps;
    private final Handler horloge = new Handler(Looper.getMainLooper());
    private final Runnable avance = new Runnable() {
        public void run() {
            if (lecteur != null && lecteur.getDuration() > 0 && !barreTemps.isPressed())
                barreTemps.setProgress((int) (1000 * lecteur.getCurrentPosition() / lecteur.getDuration()));
            horloge.postDelayed(this, 500);
        }
    };
    private final String permission = Build.VERSION.SDK_INT >= 33
            ? "android.permission.READ_MEDIA_AUDIO" : "android.permission.READ_EXTERNAL_STORAGE";

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable fond(int rayon, int... couleurs) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, couleurs);
        g.setCornerRadius(dp(rayon));
        return g;
    }

    private View ligne(int position) {
        MediaMetadata m = sons.get(visibles.get(position)).mediaMetadata;
        String titre = String.valueOf(m.title);
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, dp(8), 0, dp(8));
        TextView art = new TextView(this);
        art.setText(titre.isEmpty() ? "♪" : titre.substring(0, titre.offsetByCodePoints(0, 1)).toUpperCase());
        art.setGravity(Gravity.CENTER);
        art.setTextSize(20);
        art.setTextColor(Color.WHITE);
        float h = Math.abs(titre.hashCode() % 360);
        art.setBackground(fond(16, Color.HSVToColor(new float[]{h, .65f, .9f}),
                Color.HSVToColor(new float[]{(h + 60) % 360, .8f, .45f})));
        l.addView(art, new LinearLayout.LayoutParams(dp(54), dp(54)));
        TextView t = new TextView(this);
        t.setText(titre + "\n" + (m.artist == null ? "Artiste inconnu" : m.artist));
        t.setTextColor(Color.WHITE);
        t.setTextSize(15);
        t.setMaxLines(2);
        t.setPadding(dp(14), 0, 0, 0);
        l.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        return l;
    }

    private void filtrer(String q) {
        visibles.clear();
        for (int k = 0; k < sons.size(); k++) {
            MediaMetadata m = sons.get(k).mediaMetadata;
            if ((m.title + " " + m.artist).toLowerCase().contains(q.toLowerCase())) visibles.add(k);
        }
        liste.notifyDataSetChanged();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(12), dp(18), dp(12));
        page.setBackground(fond(0, 0xFF2A1659, 0xFF08080C, 0xFF08080C));
        etat = texte(page, 30);
        EditText recherche = new EditText(this);
        recherche.setHint("Chercher un titre ou un artiste");
        recherche.setSingleLine(true);
        recherche.setTextColor(Color.WHITE);
        recherche.setHintTextColor(0xFF9C9CAB);
        recherche.setPadding(dp(18), dp(14), dp(18), dp(14));
        recherche.setBackground(fond(18, 0x22FFFFFF, 0x11FFFFFF));
        recherche.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b2, int d) {}
            public void onTextChanged(CharSequence c, int a, int b2, int d) { filtrer(c.toString()); }
            public void afterTextChanged(Editable e) {}
        });
        page.addView(recherche);
        ListView vue = new ListView(this);
        vue.setDivider(null);
        liste = new ArrayAdapter<Integer>(this, 0, visibles) {
            @Override
            public View getView(int position, View ancien, ViewGroup parent) { return ligne(position); }
        };
        vue.setAdapter(liste);
        vue.setOnItemClickListener((p, v, pos, id) -> {
            if (lecteur == null) return;
            lecteur.setMediaItems(sons, visibles.get(pos), 0);
            lecteur.prepare();
            lecteur.play();
        });
        page.addView(vue, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout mini = new LinearLayout(this);
        mini.setOrientation(LinearLayout.VERTICAL);
        mini.setPadding(dp(12), dp(4), dp(12), dp(8));
        mini.setBackground(fond(24, 0x2EFFFFFF, 0x12FFFFFF));
        enCours = texte(mini, 16);
        enCours.setSingleLine(true);
        barreTemps = new SeekBar(this);
        barreTemps.setMax(1000);
        barreTemps.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean main) {}
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {
                if (lecteur != null && lecteur.getDuration() > 0)
                    lecteur.seekTo(lecteur.getDuration() * s.getProgress() / 1000);
            }
        });
        mini.addView(barreTemps);
        LinearLayout barre = new LinearLayout(this);
        barre.setGravity(Gravity.CENTER);
        bouton(barre, "⏮", () -> lecteur.seekToPrevious());
        jouer = bouton(barre, "▶", () -> {
            if (lecteur.isPlaying()) lecteur.pause(); else lecteur.play();
        });
        bouton(barre, "⏭", () -> lecteur.seekToNext());
        mini.addView(barre);
        page.addView(mini);
        setContentView(page);
        if (checkSelfPermission(permission) == 0) charger();
        else {
            etat.setText("Autorise l’accès à la musique");
            etat.setOnClickListener(v -> requestPermissions(new String[]{permission}, 1));
            requestPermissions(new String[]{permission}, 1);
        }
    }

    private TextView texte(LinearLayout l, int taille) {
        TextView t = new TextView(this);
        t.setTextSize(taille);
        t.setTextColor(Color.WHITE);
        t.setPadding(8, 16, 8, 16);
        l.addView(t);
        return t;
    }

    private Button bouton(LinearLayout l, String signe, Runnable action) {
        Button b = new Button(this);
        b.setText(signe);
        b.setTextSize(22);
        b.setTextColor(0xFFC6FF4D);
        b.setBackground(null);
        b.setOnClickListener(v -> { if (lecteur != null) action.run(); });
        l.addView(b);
        return b;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (r.length > 0 && r[0] == 0) charger();
    }

    private void charger() {
        sons.clear();
        String[] colonnes = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST};
        try (Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, colonnes,
                MediaStore.Audio.Media.IS_MUSIC + "!=0", null, MediaStore.Audio.Media.TITLE)) {
            while (c != null && c.moveToNext()) {
                Uri u = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0));
                sons.add(new MediaItem.Builder()
                        .setMediaId(String.valueOf(c.getLong(0)))
                        .setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(u).build())
                        .setMediaMetadata(new MediaMetadata.Builder()
                                .setTitle(c.getString(1)).setArtist(c.getString(2)).build())
                        .build());
            }
        }
        etat.setText("Ma musique");
        filtrer("");
    }

    private void actualiser() {
        CharSequence titre = lecteur.getMediaMetadata().title;
        enCours.setText(titre == null ? "" : titre);
        jouer.setText(lecteur.isPlaying() ? "⏸" : "▶");
    }

    @Override
    protected void onStart() {
        super.onStart();
        horloge.post(avance);
        futur = new MediaController.Builder(this,
                new SessionToken(this, new ComponentName(this, LectureService.class))).buildAsync();
        futur.addListener(() -> {
            if (futur.isCancelled()) return;
            try {
                lecteur = futur.get();
            } catch (Exception e) {
                etat.setText("Le lecteur n’a pas démarré");
                return;
            }
            lecteur.addListener(new Player.Listener() {
                @Override
                public void onEvents(Player p, Player.Events e) {
                    actualiser();
                }
            });
            actualiser();
        }, this::runOnUiThread);
    }

    @Override
    protected void onStop() {
        horloge.removeCallbacks(avance);
        MediaController.releaseFuture(futur);
        lecteur = null;
        super.onStop();
    }
}
