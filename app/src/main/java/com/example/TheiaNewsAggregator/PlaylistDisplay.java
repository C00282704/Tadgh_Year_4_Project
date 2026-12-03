//Author: Tadgh Fitzpatrick
//Student Number: C00282704
//Displays all articles within a given playlist that were saved by the user

package com.example.TheiaNewsAggregator;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.DragEvent;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.PopupMenu;

import com.google.gson.Gson;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


public class PlaylistDisplay extends AppCompatActivity {
    private View draggedRow;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_playlist);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ImageButton settingsButton = findViewById(R.id.settingsBtn);
        settingsButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(PlaylistDisplay.this, Settings.class));
            }
        });

        SharedPreferences prefs = getSharedPreferences("Prefs", Context.MODE_PRIVATE);
        Gson gson = new Gson();
        String jsonString = prefs.getString("Playlists", null);
        List<Playlist> playlists = gson.fromJson(jsonString, new TypeToken<List<Playlist>>() {}.getType());
        Intent receiverIntent = getIntent();
        String playlistName = receiverIntent.getStringExtra("playlist");
        Playlist playlist = null;
        if(playlists == null){
            Log.i("ERROR", "PLaylists is Null");
            EditText input = new EditText(PlaylistDisplay.this);
            new AlertDialog.Builder(PlaylistDisplay.this)
                .setTitle("Playlist is Null").setView(input)
                .setPositiveButton("Okay", (dialog, which) -> {
                    startActivity(new Intent(PlaylistDisplay.this, MainPlaylists.class));
                    finish(); 
                })
                .show();
            return;
        }

        for(int i = 0; i < playlists.size(); i++){
            if(Objects.equals(playlists.get(i).name, playlistName)){
                playlist = playlists.get(i);
                Log.i("READ_CHECK", "size=" + playlist.list.size() + " json=" + gson.toJson(playlist));
                break;
            }
        }
        if(playlist == null){
            Log.i("ERROR", "Playlist is Null");
            EditText input = new EditText(PlaylistDisplay.this);
            new AlertDialog.Builder(PlaylistDisplay.this)
                .setTitle("Playlist is Null").setView(input)
                .setPositiveButton("Okay", (dialog, which) -> dialog.dismiss())
                .show();
            startActivity(new Intent(PlaylistDisplay.this, MainPlaylists.class));
            finish();
        }else{
            TextView header = findViewById(R.id.header);
            header.setText(playlist.name);
            LinearLayout mainContainer = findViewById(R.id.LL1);
            View scroll = findViewById(R.id.MainScroll);
            final Playlist currentPlaylist = playlist;
            View.OnDragListener dragListener = (row, event) -> {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return true;

                    case DragEvent.ACTION_DRAG_ENTERED: // Move the dragged row into the hovered row's slot so the list reorders itself live.
                        if (draggedRow != null && row != draggedRow) {
                            int slot = mainContainer.indexOfChild(row);
                            mainContainer.removeView(draggedRow);
                            mainContainer.addView(draggedRow, slot);
                        }
                        return true;

                    case DragEvent.ACTION_DRAG_LOCATION: { // Auto-scrolls when dragging near the top or bottom of the screen.
                        float y = row.getTop() - scroll.getScrollY() + event.getY();
                        int edge = scroll.getHeight() / 6;
                        if (y < edge) {
                            scroll.scrollBy(0, -30);
                        } else if (y > scroll.getHeight() - edge) {
                            scroll.scrollBy(0, 30);
                        }
                        return true;
                    }

                    case DragEvent.ACTION_DRAG_ENDED: // Rebuild the article order from the row tags and save it.
                        if (draggedRow != null) {
                            draggedRow.setAlpha(1f); 
                            draggedRow = null;

                            List<Article> newOrder = new ArrayList<>();
                            for (int k = 0; k < mainContainer.getChildCount(); k++) {
                                newOrder.add((Article) mainContainer.getChildAt(k).getTag());
                            }
                            currentPlaylist.list.clear();
                            currentPlaylist.list.addAll(newOrder);
                            prefs.edit().putString("Playlists", gson.toJson(playlists)).apply();
                        }
                        return true;
                }
                return true;
            };
            for (int i2 = 0; i2 < playlist.list.size(); i2++) {
                Article article = playlist.list.get(i2);
                String plName = playlist.name;
                final Playlist finalPlaylist = playlist;

                LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                TextView tv1 = new TextView(PlaylistDisplay.this);
                tv1.setText(article.name);
                tv1.setLayoutParams(titleLp);
                tv1.setTextSize(20);
                tv1.setMaxLines(2);                                    // only allows 2 lines
                tv1.setEllipsize(android.text.TextUtils.TruncateAt.END); // adds "…" when title is cut off
                tv1.setGravity(android.view.Gravity.CENTER_VERTICAL);
                tv1.setPadding(16, 16, 16, 16);

                String link = article.link;
                LinearLayout listMain = new LinearLayout(PlaylistDisplay.this);
                listMain.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                listMain.setTag(article); // Links each row to its Article so the new order can be read back after a drag.
                listMain.setOnDragListener(dragListener);
                listMain.setOnLongClickListener(lMVar -> { // The original row is hidden while its drag shadow is shown.
                    draggedRow = lMVar;
                    lMVar.startDragAndDrop(null, new View.DragShadowBuilder(lMVar), null, 0);
                    lMVar.setAlpha(0f); 
                    return true;
                });
                listMain.setOnClickListener(lMVar -> {
                    Intent intent = new Intent(PlaylistDisplay.this, Article_Display.class);
                    intent.putExtra("uri", link);
                    intent.putExtra("playlist", plName);
                    intent.putExtra("index", mainContainer.indexOfChild(lMVar));
                    startActivity(intent);
                });

                Button editButton = new Button(PlaylistDisplay.this);
                editButton.setText(getResources().getString(R.string.Edit));
                LinearLayout.LayoutParams editLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                editLp.gravity = android.view.Gravity.CENTER_VERTICAL;
                editButton.setLayoutParams(editLp);
                editButton.setTextSize(18);
                editButton.setOnClickListener(v -> {
                    PopupMenu popupMenu = new PopupMenu(this, v);
                    popupMenu.getMenuInflater().inflate(R.menu.edit_article_btn, popupMenu.getMenu());

                    popupMenu.setOnMenuItemClickListener(item -> {
                        int itemId = item.getItemId();
                        if (itemId == R.id.changeName) {
                            EditText input = new EditText(v.getContext());
                            input.setHint("Enter new name");
                            new AlertDialog.Builder(v.getContext())
                                .setTitle("Change Name").setView(input)
                                .setPositiveButton("Apply", (dialog, which) -> {
                                        String userText = input.getText().toString();
                                        if (!userText.isEmpty()) {
                                            article.name = userText;
                                            for(int i3 = 0; i3 < playlists.size(); i3++){
                                                if(Objects.equals(playlists.get(i3).name, plName)){
                                                    playlists.set(i3, finalPlaylist);
                                                    prefs.edit().putString("Playlists", gson.toJson(playlists)).apply();
                                                    Intent intent = new Intent(PlaylistDisplay.this, PlaylistDisplay.class);
                                                    intent.putExtra("playlist", plName);
                                                    startActivity(intent);
                                                    finish();
                                                    break;
                                                }
                                            }
                                        }

                                    })
                                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                                .show();
                            return true;
                        } else if (itemId == R.id.delete) {
                            new AlertDialog.Builder(v.getContext())
                                .setTitle("Delete "+article.name+"?")
                                .setPositiveButton("Yes", (dialog, which) -> {
                                        finalPlaylist.list.remove(article);
                                        for(int i3 = 0; i3 < playlists.size(); i3++){
                                            if(Objects.equals(playlists.get(i3).name, plName)){
                                                playlists.set(i3, finalPlaylist);
                                                prefs.edit().putString("Playlists", gson.toJson(playlists)).apply();
                                                Intent intent = new Intent(PlaylistDisplay.this, PlaylistDisplay.class);
                                                intent.putExtra("playlist", plName);
                                                startActivity(intent);
                                                finish();
                                                break;
                                            }
                                        }
                                    })
                                .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                                .show();
                            return true;
                        }
                        return false;
                    });
                    popupMenu.show();
                });

                listMain.addView(tv1);
                listMain.addView(editButton);
                mainContainer.addView(listMain);
            }
        }
    }
    @Override
    protected void onRestart() {
        super.onRestart();
        recreate();   // rebuild the list from SharedPreferences
    }
}