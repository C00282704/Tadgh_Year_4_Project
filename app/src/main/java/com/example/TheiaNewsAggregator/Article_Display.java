//Author: Tadgh Fitzpatrick
//Student Number: C00282704
//Shows an article in a WebView and can read it aloud with Text-To-Speech.

package com.example.TheiaNewsAggregator;
import static com.example.TheiaNewsAggregator.R.id.textToSpeechButton;
import static java.util.Locale.ENGLISH;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.EditText;
import android.widget.Button;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.ArrayList;
import java.util.List;

public class Article_Display extends AppCompatActivity {

    TextToSpeech tts;
    boolean ttsPressed = false; //tracks whether the play tts button has been pressed
    ImageButton ttsButton;
    ImageButton favorited;
    TextView contentView;
    WebView article;

    Thread thread1;

    String uri;
    String title;
    String playlistName;
    int articleIndex; //holds the articles position in its playlist
    boolean contentReady = false; //Tracks whether the content is ready to be displayed
    boolean pendingSpeak = false; //tracks whether the tts is should speak but text isn't displayed yet

    // The below javascript pulls readable text out of the article

    private static final String EXTRACT_JS =
    "(function () {" +
    "  var tags = 'nav,header,footer,aside,figure,button,[role=navigation],[role=banner],[role=contentinfo],[role=complementary]';" +
    "  function grab(root) {" +
    "    var text = []; " +
    "    var ps = root.querySelectorAll('p');" +
    "    for (var i = 0; i < ps.length; i++) {" +
    "      var j = ps[i].closest(tags);" +
    "      if (j && root.contains(j)){ " +
    "           continue; }" +
    "      var t = ps[i].innerText.trim();" +
    "      if (t.split(/\\s+/).length < 5){ " +
    "           continue; }" +
    "      text.push(t);" +
    "    }" +
    "    return text;" +
    "  }" +
    "  var best = []; " +
    "  var bestLen = 0;" +
    "  var c = document.querySelectorAll('[itemprop=articleBody], article, main, [role=main]');" +
    "  for (var i = 0; i < c.length; i++) {" +
    "    var p = grab(c[i]);" +
    "    len = p.join('').length;" +
    "    if (len > bestLen) { " +
    "       best = p;" +
    "       bestLen = len;" +
    "    }  " +
    "  }    " +
    "  if (bestLen < 200){" + 
    "     best = grab(document.body);" +
    "  }        " +
    "  window.INTERFACE.processContent(best.join('\\n\\n'));" +
    "})();";

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        if (thread1 != null && thread1.isAlive()) {
            thread1.interrupt();
        }
    }

    //This makes sure the playlist the article is in is up to date
    @Override
    protected void onRestart() {
        super.onRestart();
        recreate();   // reloads from SharedPreferences
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Intent receiverIntent = getIntent();
        uri = receiverIntent.getStringExtra("uri");
        title = receiverIntent.getStringExtra("title");
        playlistName = receiverIntent.getStringExtra("playlist");
        articleIndex = receiverIntent.getIntExtra("index", -1);

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_article_display);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int i) {
                if(i != TextToSpeech.ERROR){
                    tts.setLanguage(ENGLISH);
                }
            }
        });
        // Since only the final chunk means the article is finished this checks for that
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onDone(String s) {
                if (runTTS.LAST_ID.equals(s)) {
                    runOnUiThread(() -> {
                        onArticleFinished();
                    });
                }
            }

            @Override
            public void onError(String s) {
                runOnUiThread(() -> {
                        onArticleFinished();
                    });
            }

            @Override
            public void onStart(String s) {
                
            }
        });

        article = findViewById(R.id.WebView);
        article.loadUrl(uri);

        favorited = findViewById(R.id.favoriteButton);
        SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
        Gson gson = new Gson();

        favorited.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String freshJson = prefs.getString("Playlists", null);
                List<Playlist> playlists;
                if (freshJson != null) {
                    playlists = gson.fromJson(freshJson, new TypeToken<List<Playlist>>() {}.getType());
                } else {
                    playlists = new ArrayList<Playlist>();
                }

            if (playlists.isEmpty()) {
                    Toast.makeText(view.getContext(), "No playlists available", Toast.LENGTH_SHORT).show();
                    return;
                }

                final int[] selectedIndex = {-1};
                Playlist[] playlistArray = playlists.toArray(new Playlist[0]);

                CharSequence[] playlistNames = new CharSequence[playlistArray.length];
                for (int i = 0; i < playlistArray.length; i++) {
                    playlistNames[i] = playlistArray[i].name;
                }

                new AlertDialog.Builder(view.getContext())
                        .setTitle("Save to Playlist")
                        .setSingleChoiceItems(playlistNames, -1, (dialog, which) -> {
                            selectedIndex[0] = which;
                        })
                        .setPositiveButton("Save", (dialog, which) -> {
                            if (selectedIndex[0] == -1) {
                                Toast.makeText(view.getContext(), "Please select a Playlist", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            //Lets user change name of article entered into playlist
                            EditText input = new EditText(view.getContext());
                            input.setText(title);
                            String playlistName = playlistArray[selectedIndex[0]].name;

                            new AlertDialog.Builder(view.getContext())
                                .setTitle("Change Article Name?").setView(input)
                                .setPositiveButton("Yes", (dialog2, selectOpt) -> {
                                    String name = input.getText().toString();
                                    playlistArray[selectedIndex[0]].addArticle(new Article(name, uri));
                                    prefs.edit().putString("Playlists", gson.toJson(playlistArray)).apply();
                                    Log.i("SAVE_CHECK_POS", gson.toJson(playlistArray));;
                                })
                                .setNegativeButton("No", (dialog2, selectOpt) -> {
                                    String name = title;
                                    playlistArray[selectedIndex[0]].addArticle(new Article(name, uri));
                                    prefs.edit().putString("Playlists", gson.toJson(playlistArray)).apply();
                                    Log.i("SAVE_CHECK_NEG", gson.toJson(playlistArray));;
                                })
                            .show();
                        })
                        .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                        .show();
            }
        });
        contentView = (TextView) findViewById(R.id.contentView);
                
        ttsButton = findViewById(textToSpeechButton);
        ttsButton.setOnClickListener(view -> {
            if (!ttsPressed) {
                startTTS();
            } else {
                stopTTS();
            }
        });

        // Lets the page's JavaScript pass text back to Java. 
        // It's called off the UI thread, so post() is used to update the TextView. 
        // If pendingSpeak is true, start speaking now.
        class MyJavaScriptInterface {
            public MyJavaScriptInterface(TextView aContentView) {
                contentView = aContentView;
            }

            @JavascriptInterface
            public void processContent(String aContent) {
                final String content = aContent;
                contentView.post(new Runnable() {
                    public void run() {
                        contentView.setText(content);
                        if (!content.isEmpty()) {
                            contentReady = true;
                            if (pendingSpeak) {
                                pendingSpeak = false;
                                speak();
                            }
                        }
                    }
                });
            }
        }
        article.getSettings().setDomStorageEnabled(true);
        article.getSettings().setJavaScriptEnabled(true);
        article.addJavascriptInterface(new MyJavaScriptInterface(contentView), "INTERFACE");
        article.setWebViewClient(new WebViewClient() {
            // Runs the extraction only once the page has fully loaded.
           @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(EXTRACT_JS, null);
            }
        });
    }
    
    private void startTTS() {
        ttsPressed = true;
        ttsButton.setImageResource(android.R.drawable.ic_lock_silent_mode_off);
        if (contentReady) {
            speak();
        } else {
            pendingSpeak = true;
        }
    }

    private void stopTTS() {
        ttsPressed = false;
        pendingSpeak = false;
        ttsButton.setImageResource(android.R.drawable.ic_lock_silent_mode);
        if (thread1 != null) {
            thread1.interrupt();
        }
        tts.stop();
    }

    private void speak() {
        thread1 = new Thread(new runTTS(contentView.getText().toString(), tts));
        thread1.start();
    }

    // When an article finishes, remove it from the playlist and start the next one. 
    private void onArticleFinished() {
        if (!ttsPressed){   // incase user pressed stop, stops the article being removed
            return;          
        }
        if (removeCurrentArticle()) {
            articleIndex--;
        }
        playNextArticle();
    }

    private void playNextArticle() {
        if (!ttsPressed) {
            return;                  
        }
        String next = findNextLink();
        if (next == null) {
            stopTTS();                
            return;
        }
        articleIndex++;
        uri = next;
        contentReady = false;
        pendingSpeak = true;
        contentView.setText("");
        article.loadUrl(uri);
    }

    private String findNextLink() {
        if (playlistName == null || articleIndex < 0) {
            return null;
        }
        String json = getSharedPreferences("Prefs", Context.MODE_PRIVATE).getString("Playlists", null);
        List<Playlist> lists = new Gson().fromJson(json, new TypeToken<List<Playlist>>() {}.getType());
        if (lists == null) {
            return null;
        }
        for (Playlist p : lists) {
            if (playlistName.equals(p.name)) {
                if (articleIndex + 1 < p.list.size()) {
                    return p.list.get(articleIndex + 1).link;
                }
                return null;
            }
        }
        return null;
    }

    // Checks the URI matches before removing, in case the playlist changed while this screen was open.
    private boolean removeCurrentArticle() {
        if (playlistName == null || articleIndex < 0) {
            return false;
        }
        SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String json = prefs.getString("Playlists", null);
        List<Playlist> lists = gson.fromJson(json, new TypeToken<List<Playlist>>() {}.getType());
        if (lists == null) {
            return false;
        }
        for (Playlist p : lists) {
            if (playlistName.equals(p.name)) {
                if (articleIndex < p.list.size() && uri.equals(p.list.get(articleIndex).link)) {
                    p.list.remove(articleIndex);
                    prefs.edit().putString("Playlists", gson.toJson(lists)).apply();
                    return true;
                }
                return false;
            }
        }
        return false;
    }
}