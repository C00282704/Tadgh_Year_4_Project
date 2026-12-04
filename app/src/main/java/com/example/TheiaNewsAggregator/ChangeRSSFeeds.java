//Author: Tadgh Fitzpatrick
//Student Number: C00282704
//Allows the user to change what feeds the app draws articles from to display on the main screen

package com.example.TheiaNewsAggregator;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import android.widget.EditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.gson.JsonSyntaxException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.IOException;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import android.webkit.URLUtil;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.concurrent.TimeUnit;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public class ChangeRSSFeeds extends AppCompatActivity {

    Set<String> prefLinks = new LinkedHashSet<>(); // Currently ticked feeds. LinkedHashSet avoids duplicates and keeps order.

    private final ExecutorService backgroundExecutor = Executors.newFixedThreadPool(4);
    private static final OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(5, TimeUnit.SECONDS)
                .build();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_change_rssfeeds);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        LinearLayout mainContainer = findViewById(R.id.LLMain);
    
        //What this file is to do:
        //Get the amount of rows
        //Get the name for each Site for the CheckBox Names
        //Get for CBS, add on click that adds them to array
        //Add Button apply, that saves chosen rss feed links to preferences for Main to pull

        Button applyButton = findViewById(R.id.applyButton);
        applyButton.setOnClickListener(new View.OnClickListener(){
            public void onClick(View v){
                SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
                Gson gson = new Gson();
                String json = gson.toJson(prefLinks);
                prefs.edit().putString("feedUrls", json).apply();
                Log.i("FEEDS", json);
                new AlertDialog.Builder(v.getContext())
                .setTitle("Feeds updated")
                .setMessage("Your selected feeds have been updated")
                .setPositiveButton("OK", (dialog, which) -> {
                    finish();
                })
                .show();

            }
        });

        SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String jsonString = prefs.getString("RSSFeeds", null); // "RSSFeeds" = every feed the user has added.
        List<String> urls = new ArrayList<>();
        try{
            urls = gson.fromJson(jsonString, new TypeToken<List<String>>() {}.getType());
        }catch(JsonSyntaxException j){
            urls = new ArrayList<>();
        }

        if(urls == null || urls.isEmpty()){
            urls = new ArrayList<>();
            urls.add("https://www.derryjournal.com/rss");
            urls.add("https://www.irishtimes.com/cmlink/news-1.1319192");
            String json = gson.toJson(urls);
            prefs.edit().putString("RSSFeeds", json).apply();
        }
        /////////////////////////////////////////////////////
        //Create check boxes below, using urls
        /////////////////////////////////////////////////////

        String newJString = prefs.getString("feedUrls", null); //"feedUrls" = only the ticked feeds;
        List<String> selUrls;
        if (newJString != null) {
            try{
                selUrls = gson.fromJson(newJString, new TypeToken<List<String>>() {}.getType());
            }catch(JsonSyntaxException j){
                selUrls = new ArrayList<String>();
            }
        } else {
            selUrls = new ArrayList<String>();
        }
        final List<String> selectedUrls = selUrls;
        prefLinks.addAll(selUrls);   // start from whats already saved
        supabaseFeeds(mainContainer, selUrls);

        final List<String> finalUrls = urls;
        ImageButton addButton = findViewById(R.id.addFeedButton);
        addButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                EditText input = new EditText(v.getContext());
                input.setHint("Enter NEW Feed");
                Log.i("LOG", "BUTTON PRESSED");
                new AlertDialog.Builder(v.getContext())
                    .setTitle("New Feed").setView(input)
                    .setPositiveButton("Add", (dialog, which) -> {
                            String userText = input.getText().toString().trim();
                            if (!userText.isEmpty() && isValidUrlSyntax(userText)) {
                                String jString = prefs.getString("RSSFeeds", null);
                                List<String> feeds;
                                if (jString != null) {
                                    try{
                                        feeds = gson.fromJson(jString, new TypeToken<List<String>>() {}.getType());
                                        boolean duplicate = false;
                                        for(int i=0; i < feeds.size(); i++){
                                            if (feeds.get(i).equals(userText)) { 
                                                duplicate = true; 
                                                break; 
                                            }
                                        }
                                        if (duplicate) {
                                            new AlertDialog.Builder(v.getContext())
                                                .setTitle("DUPLICATE URL")
                                                .setMessage("The URL you entered already exists")
                                                .setPositiveButton("OK", null)
                                                .show();
                                        } else {
                                            feeds.add(userText);
                                            prefs.edit().putString("RSSFeeds", gson.toJson(feeds)).apply();
                                            addFeedCheckBox(mainContainer, userText, true);
                                        }
                                    }catch(JsonSyntaxException j){
                                        feeds = new ArrayList<String>();
                                    }
                                } else {
                                    feeds = new ArrayList<String>();
                                }
                            }else{
                                new AlertDialog.Builder(v.getContext())
                                .setTitle("Invalid RSS Feed URL")
                                .setMessage("The URL you entered isn't a valid web address.")
                                .setPositiveButton("OK", null)
                                .show();
                            }
                        })
                    .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                    .show();
            }
        });
        createCheckBoxes(mainContainer, finalUrls, prefLinks, selectedUrls);
    }
    @Override
    protected void onDestroy() {
        super.onDestroy();
        backgroundExecutor.shutdownNow();
    }

    private String getFeedDisplayName(String feedUrl) {
        String feedTitle = fetchFeedTitle(feedUrl); //Check RSS for site name
        if (feedTitle != null){
            return feedTitle;
        }

        String siteName = getOgSiteName(feedUrl); //Checks Feeds origin site for site name.
        if (siteName != null){
            return siteName;
        }

        HttpUrl url = HttpUrl.parse(feedUrl);

        //Further fallbacks is the first 2 fail.
        if(url == null){
            return feedUrl;
        }else{
            if (url.topPrivateDomain() != null){
                return url.topPrivateDomain(); //Gets the domain for fallback name.
            }else{
                return url.host();//gets the host for the fallback name.
            }
        }
    }

    private String getOgSiteName(String feedUrl) {
        HttpUrl url = HttpUrl.parse(feedUrl);
        if (url == null){
            return null;
        }
        HttpUrl home = url.newBuilder().encodedPath("/").query(null).fragment(null).build();

        Request request = new Request.Builder()
                .url(home)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android) RSSReader")
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null){
                return null;
            }
            Document doc = Jsoup.parse(response.body().string(), home.toString());
            String name = doc.select("meta[property=og:site_name]").attr("content").trim();
            if(name.isEmpty()){
                return null;
            }
            return name;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    private String fetchFeedTitle(String feedUrl) {
        Request request = new Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "Mozilla/5.0 (Android) TheiaNewsAggregator")
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null){
                return null;
            }

            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
            parser.setInput(response.body().byteStream(), null);
            return extractFeedTitle(parser);
        } catch (IOException | XmlPullParserException | IllegalArgumentException e) {
            return null;
        }
    }
    static String extractFeedTitle(XmlPullParser parser) throws XmlPullParserException, IOException {
        int containerDepth = -1;

        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                String tag = parser.getName();
                int depth = parser.getDepth();

                // Rejects non-RSS/Atom docs by checking the root tag. 
                if (depth == 1 && !tag.equals("rss") && !tag.equals("feed") && !tag.equals("RDF")) {
                    return null;
                }

                if (tag.equals("channel") || tag.equals("feed")) {
                    containerDepth = depth;
                } else if (tag.equals("title") && depth == containerDepth + 1) {
                    String title = parser.nextText().trim();
                    if(title.isEmpty()){
                        return null;
                    } else{
                       return title; 
                    }
                    
                }
            }
            event = parser.next();
        }
        return null;
    }

    public boolean isValidUrlSyntax(String urlString) {
        if (urlString == null || urlString.trim().isEmpty()) {
            return false;
        }
        if (!URLUtil.isValidUrl(urlString)) {
            return false;
        }
        try {
            new URL(urlString); // Throws if malformed
            return urlString.startsWith("http://") || urlString.startsWith("https://");
        } catch (MalformedURLException e) {
            return false;
        }
    }
    private void addFeedCheckBox(LinearLayout container, String feedUrl, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(feedUrl);
        cb.setOnCheckedChangeListener((b, isChecked) -> {
            if (isChecked) {
                prefLinks.add(feedUrl); 
            }else {
                prefLinks.remove(feedUrl);
            }
        });
        cb.setChecked(checked);
        container.addView(cb, new LinearLayout.LayoutParams(205, 350));

        backgroundExecutor.execute(() -> {
            String title = getFeedDisplayName(feedUrl);
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed() && title != null){
                    cb.setText(title);
                }
            });
        });
    }
    public void createCheckBoxes(LinearLayout mainContainer, List<String> feeds, Set<String> urls, List<String> selectedUrls){
        for (int i = 0; i < feeds.size(); i++) {
            Log.i("LOG", "Check Box Creating");
            //Create button
            LinearLayout newLayout = new LinearLayout(ChangeRSSFeeds.this);
            CheckBox newCB = new CheckBox(ChangeRSSFeeds.this);
            newCB.setText(feeds.get(i));
            int index = i;
            String feedUrl = feeds.get(i);
            newCB.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (isChecked) {
                        urls.add(feedUrl);
                    } else {
                        urls.remove(feedUrl);
                    }
                }
            });
            for(int i2 = 0; i2 < selectedUrls.size(); i2++){
                if(selectedUrls.get(i2).equals(feeds.get(i))){
                    newCB.setChecked(true);
                    break;
                }
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(205, 350);
            newCB.setLayoutParams(lp);

            newLayout.addView(newCB);
            mainContainer.addView(newLayout);

            backgroundExecutor.execute(() -> {
                String title = getFeedDisplayName(feedUrl);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    } 
                    if (title != null) {
                        newCB.setText(title);
                    }
            });
        });
        }
    }
    public void supabaseFeeds(LinearLayout mainContainer, List<String> selectedUrls){
        Log.e("SUPABASE", "about to start thread");
        backgroundExecutor.execute(() -> {
            List<String> names = new ArrayList<>();
            List<Bitmap> images = new ArrayList<>();
            List<String> links = new ArrayList<>();
            String url = "https://zganowuduwhsgxdhlxcl.supabase.co/rest/v1/RSSFeeds";
            String key = "sb_publishable_vSfZh1SKFxeBtuTdmErOSQ_hI7Ml1rU";


            Request request = new Request.Builder().url(url).addHeader("apikey", key).addHeader("Authorization", "Bearer " + key).build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    Log.e("SUPABASE FAIL", "code=" + response.code());
                    return;
                }

                String responseString = response.body().string();
                JSONArray jsonArray = new JSONArray(responseString);

                // Loop through each row
                for (int i = 0; i < jsonArray.length(); i++) {
                    JSONObject row = jsonArray.getJSONObject(i);
                    String name = row.optString("name", "");
                    String link = row.optString("link", "");
                    if (name.isEmpty() || link.isEmpty()) {
                        continue;
                    }
                    Bitmap logo = null;
                    String logoName = row.optString("logoName", "");
                    if (!logoName.isEmpty()) {
                        String imageUrl = "https://zganowuduwhsgxdhlxcl.supabase.co/storage/v1/object/public/FeedImages/" + logoName;
                        Request imageNameRequest = new Request.Builder().url(imageUrl).addHeader("apikey", key).addHeader("Authorization", "Bearer " + key).build();

                        try (Response imageResponse = client.newCall(imageNameRequest).execute()) {
                            if (imageResponse.isSuccessful() && imageResponse.body() != null) {
                                byte[] imageBytes = imageResponse.body().bytes();
                                logo = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                            }
                        } catch (Exception e) {
                            Log.e("SUPABASE", "Failed to load logo: " + logoName, e);
                        }
                    }
                    names.add(name);
                    links.add(link);
                    images.add(logo);   // always added, even if null, so the lists stay the same length
                }
            } catch (IOException | JSONException e) {
                Log.e("SUPABASE", "Failed to load feeds", e);
                return;
            }
            if (!names.isEmpty()) {
                if (Thread.currentThread().isInterrupted()){
                    return; 
                }
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()){
                        return;
                    }
                    // LinearLayout mainContainer = findViewById(R.id.LLMain);
                    for (int i = 0; i < names.size(); i++) {
                        Log.i("LOG", "Making Checkboxes");
                        //Create button
                        LinearLayout newLayout = new LinearLayout(ChangeRSSFeeds.this);
                        CheckBox newCB = new CheckBox(ChangeRSSFeeds.this);
                        newCB.setText(names.get(i));//RSS Feed Name
                        String link = links.get(i);
                        int index = i;
                        newCB.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                            @Override
                            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                                if (isChecked) {
                                    prefLinks.add(links.get(index));
                                } else {
                                    prefLinks.remove(links.get(index));
                                }
                            }
                        });
                        newCB.setChecked(selectedUrls.contains(link));

                        ImageView newLogo = new ImageView(ChangeRSSFeeds.this);
                        newLogo.setImageBitmap(images.get(i));

                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(205, 350);
                        newCB.setLayoutParams(lp);
                        newLogo.setLayoutParams(lp);

                        newLayout.addView(newCB);
                        newLayout.addView(newLogo);
                        mainContainer.addView(newLayout);
                    }
                });
            }});
    }

}