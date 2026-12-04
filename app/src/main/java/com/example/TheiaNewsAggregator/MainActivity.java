//Author: Tadgh Fitzpatrick
//Student Number: C00282704
//Displays all articles from all RSS Feeds the user is subscribed to
package com.example.TheiaNewsAggregator;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.app.AlertDialog;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import android.widget.ProgressBar;
import com.bumptech.glide.Glide;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;


public class MainActivity extends AppCompatActivity {

    private static final OkHttpClient client = new OkHttpClient.Builder().followRedirects(true).build();
    private ProgressBar loadingSpinner;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ScrollView scrollMain = findViewById(R.id.MainScroll);
        ScrollView scrollPlaylist = findViewById(R.id.PlayScroll);
        scrollMain.setVisibility(View.VISIBLE);
        scrollPlaylist.setVisibility(View.GONE);

        Button playListBtn = findViewById(R.id.PlaylistBtn);
        playListBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, MainPlaylists.class));
            }
        });
        @SuppressLint({"MissingInflatedId", "LocalSuppress"}) ImageButton settingsButton = findViewById(R.id.settingsBtn);
        settingsButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, Settings.class));
            }
        });
        SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String jsonString = prefs.getString("feedUrls", null);
        List<String> urls = gson.fromJson(jsonString, new TypeToken<List<String>>() {}.getType());

        // defaults back to RTÉ News on first opening of app or no feeds selected.
        if (urls == null || urls.isEmpty()) {
            List<String> list = new ArrayList<>();
            list.add("https://www.rte.ie/feeds/rss/?index=/news/"); 
            String json = gson.toJson(list);
            prefs.edit().putString("feedUrls", json).apply();
            urls = new ArrayList<>();
            urls.add("https://www.rte.ie/feeds/rss/?index=/news/");

        }

        List<String> finalUrls = urls;
        loadingSpinner = findViewById(R.id.loadingSpinner);
        loadingSpinner.setVisibility(View.VISIBLE);

        ExecutorService executor = Executors.newFixedThreadPool(4);
        AtomicInteger remaining = new AtomicInteger(urls.size());

        for (String url : urls) {
            executor.execute(() -> {
                try {
                    List<RssArticle> articles = getFeedDetails(url);
                    if (articles != null && !articles.isEmpty()) {
                        runOnUiThread(() -> addArticles(articles));
                    }
                } catch (Exception e) {
                    Log.e("FeedLoad", "Failed: " + url, e);
                } finally {
                    if (remaining.decrementAndGet() == 0) {
                        runOnUiThread(() -> loadingSpinner.setVisibility(View.GONE));
                    }
                }
            });
        }
        executor.shutdown();
    }
    private void addArticles(List<RssArticle> articles) {
        if (isDestroyed()) return; // user left the screen before loading finished
        loadingSpinner.setVisibility(View.GONE); // hide as soon as anything shows

        LinearLayout mainContainer = findViewById(R.id.LL1);
        for (RssArticle article : articles) {
            LinearLayout listMain = new LinearLayout(this);
            listMain.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView tv1 = new TextView(this);
            tv1.setText(article.title);
            tv1.setLayoutParams(new LinearLayout.LayoutParams(205, 350));

            FrameLayout imageHolder = new FrameLayout(this);
            imageHolder.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 350));

            ImageView iv1 = new ImageView(this);
            iv1.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            if (article.image != null) {
                Glide.with(this).load(article.image).into(iv1);
            }

            ImageButton favBtn = new ImageButton(this);
            favBtn.setImageResource(android.R.drawable.star_big_on);
            favBtn.setRotationY(-180f); // matches android:rotationY="-180" in your layout
            FrameLayout.LayoutParams favParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.END);
            favParams.setMargins(dp(6), dp(6), dp(6), dp(6));
            favBtn.setLayoutParams(favParams);
            favBtn.setOnClickListener(v -> showSaveToPlaylistDialog(article.title, article.link));

            imageHolder.addView(iv1);
            imageHolder.addView(favBtn);

            listMain.setOnClickListener(v -> {
                Intent intent = new Intent(this, Article_Display.class);
                intent.putExtra("uri", article.link);
                intent.putExtra("title", article.title);
                startActivity(intent);
            });

            listMain.addView(tv1);
            listMain.addView(imageHolder);
            mainContainer.addView(listMain);
        }
    }
    private void showSaveToPlaylistDialog(String title, String link) {
    SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
    Gson gson = new Gson();

    // Re-read every time so it stays in sync with changes made in other screens
    String json = prefs.getString("Playlists", null);
    List<Playlist> playlists = null;
    if (json != null) {
        playlists = gson.fromJson(json, new TypeToken<List<Playlist>>() {}.getType());
    }
    if (playlists == null || playlists.isEmpty()) {
        Toast.makeText(this, "No playlists available", Toast.LENGTH_SHORT).show();
        return;
    }

    CharSequence[] names = new CharSequence[playlists.size()];
    for (int i = 0; i < playlists.size(); i++) {
        names[i] = playlists.get(i).name;
    }

    final List<Playlist> finalPlaylists = playlists;
    final int[] selected = {-1};

    new AlertDialog.Builder(this)
            .setTitle("Save to Playlist")
            .setSingleChoiceItems(names, -1, (d, which) -> selected[0] = which)
            .setPositiveButton("Save", (d, which) -> {
                if (selected[0] == -1) {
                    Toast.makeText(this, "Please select a Playlist", Toast.LENGTH_SHORT).show();
                    return;
                }
                EditText input = new EditText(this);
                input.setText(title);

                new AlertDialog.Builder(this)
                        .setTitle("Change Article Name?")
                        .setView(input)
                        .setPositiveButton("Yes", (d2, w2) -> saveToPlaylist(
                                prefs, gson, finalPlaylists, selected[0],
                                input.getText().toString(), link))
                        .setNegativeButton("No", (d2, w2) -> saveToPlaylist(
                                prefs, gson, finalPlaylists, selected[0], title, link))
                        .show();
            })
            .setNegativeButton("Cancel", null)
            .show();
}

private void saveToPlaylist(SharedPreferences prefs, Gson gson, List<Playlist> playlists,
                            int index, String name, String link) {
    Playlist target = playlists.get(index);
    target.addArticle(new Article(name, link));
    prefs.edit().putString("Playlists", gson.toJson(playlists)).apply();
    Toast.makeText(this, "Saved to " + target.name, Toast.LENGTH_SHORT).show();
}

private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
}

    public static List<RssArticle> getFeedDetails(String feedUrl) throws IOException {
        try {
            Request request = new Request.Builder().url(feedUrl).header("User-Agent", "RssFeedParser2/1.0").build();
            String valResponse;
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    System.out.println("HTTP error: " + response.code());
                    return null;
                }
                valResponse = response.body().string();
            }

            Pattern ITEM_PATTERN = Pattern.compile("<item[^>]*>(.*?)</item>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

            Pattern TITLE_PATTERN = Pattern.compile("<title[^>]*>\\s*(?:<!\\[CDATA\\[)?(.*?)(?:]]>)?\\s*</title>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);

            Pattern LINK_PATTERN = Pattern.compile("<link[^>]*>\\s*(?:<!\\[CDATA\\[)?(.*?)(?:]]>)?\\s*</link>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);


            Matcher articleMatcher = ITEM_PATTERN.matcher(valResponse);

            List<RssArticle> articles = new ArrayList<>();

            while (articleMatcher.find()) {
                String block = articleMatcher.group(1);
                RssArticle article = new RssArticle();

                article.title = findString(TITLE_PATTERN, block);
                article.link = findString(LINK_PATTERN, block);
                article.image = findImage(block);

                if (article.title != null){
                    article.title = article.title.strip();
                }

                if (article.link != null) {
                    article.link = article.link.strip();
                }
                articles.add(article);

            }
            return articles;
        }catch (MalformedURLException mue) {
            Log.i("Error", mue.toString());
        } catch (IOException ioe) {
            Log.i("Error", ioe.toString());
        }
        return null;
    }

    private static String findString(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);

        if(m.find()){
            return m.group(1);
        }
        return null;
    }


    private static final Pattern IMG_PATTERN_1 = Pattern.compile("<media:(?:content|thumbnail)[^>]+url=[\"'](.*?)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMG_PATTERN_2 = Pattern.compile("<enclosure[^>]+url=[\"'](.*?)[\"'][^>]+type=[\"']image/", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMG_PATTERN_3 = Pattern.compile("<img[^>]+src=[\"'](.*?)[\"']", Pattern.CASE_INSENSITIVE);

    private static String findImage(String block) {
        for (Pattern p : new Pattern[]{IMG_PATTERN_1, IMG_PATTERN_2, IMG_PATTERN_3}) {
            String url = findString(p, block);
            if (url != null && !url.contains("none-800.jpg") && !url.contains("/none-")) {
                return url;
            }
        }
        return null;
    }

    public static class RssArticle {
        public String title;
        public String link;
        public String image;
    }
}