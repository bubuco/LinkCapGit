package com.example.linkcatcher;

import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.cardview.widget.CardView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import yuku.ambilwarna.AmbilWarnaDialog;

public class MainActivity extends AppCompatActivity {

    View btnAll;
    RecyclerView recyclerAll;
    ImageButton plusButton, AtoZButton, SettingButton;
    LinearLayout categoryContainer;

    int selectedColor = Color.parseColor("#4CAF50");
    boolean isAscending = true;

    private List<JSONObject> tipList = new ArrayList<>();
    private TipAdapter tipAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences sharedPreferences = getSharedPreferences("AppSettings", MODE_PRIVATE);
        boolean isDarkMode = sharedPreferences.getBoolean("DarkMode", false);
        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btnAll = findViewById(R.id.btnAll);
        recyclerAll = findViewById(R.id.recyclerAll);
        plusButton = findViewById(R.id.plusButton);
        AtoZButton = findViewById(R.id.AtoZButton);
        SettingButton = findViewById(R.id.SettingButton);
        categoryContainer = findViewById(R.id.categoryContainer);
        View mainRoot = findViewById(R.id.main);

        if (isDarkMode) {
            mainRoot.setBackgroundColor(Color.parseColor("#121212"));
            categoryContainer.setBackgroundColor(Color.parseColor("#2C2C2C"));
        } else {
            mainRoot.setBackgroundColor(Color.parseColor("#FFFFFF"));
            categoryContainer.setBackgroundColor(Color.parseColor("#F8F9FA"));
        }

        recyclerAll.setLayoutManager(new LinearLayoutManager(this));
        tipAdapter = new TipAdapter(tipList, "모두보기");
        recyclerAll.setAdapter(tipAdapter);

        loadCategoriesFromStorage();
        loadLinksFromStorage("모두보기");

        SettingButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettingsScreen();
            }
        });

        btnAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (recyclerAll.getVisibility() == View.GONE) recyclerAll.setVisibility(View.VISIBLE);
                else recyclerAll.setVisibility(View.GONE);
            }
        });

        plusButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddCategoryDialog();
            }
        });

        AtoZButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sortCategories();
            }
        });

        handleSharedIntent();
    }

    private void handleSharedIntent() {
        Intent intent = getIntent();
        String action = intent.getAction();
        String type = intent.getType();

        if (Intent.ACTION_SEND.equals(action) && type != null) {
            if ("text/plain".equals(type)) {
                String sharedText = intent.getStringExtra(Intent.EXTRA_TEXT);
                if (sharedText != null && (sharedText.contains("http://") || sharedText.contains("https://"))) {
                    showLinkSaveBar(sharedText);
                }
            }
        }
    }

    private void saveLinkData(String categoryName, String title, String link) {
        SharedPreferences prefs = getSharedPreferences("AppLinks", MODE_PRIVATE);
        String existingLinks = prefs.getString(categoryName, "[]");

        try {
            JSONArray jsonArray = new JSONArray(existingLinks);
            JSONObject newLinkObj = new JSONObject();

            newLinkObj.put("title", title);
            newLinkObj.put("url", link);

            jsonArray.put(newLinkObj);

            SharedPreferences.Editor editor = prefs.edit();
            editor.putString(categoryName, jsonArray.toString());
            editor.apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void fetchTitleAndSave(String categoryName, String urlStr, Dialog dialog) {
        new Thread(() -> {
            String extractedTitle = urlStr;
            try {
                URL url = new URL(urlStr);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);

                BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                String line;
                StringBuilder html = new StringBuilder();
                while ((line = reader.readLine()) != null) {
                    html.append(line);
                    if (html.indexOf("</title>") != -1 || html.indexOf("</TITLE>") != -1) {
                        break;
                    }
                }
                reader.close();

                Pattern p = Pattern.compile("<title>(.*?)</title>", Pattern.CASE_INSENSITIVE);
                Matcher m = p.matcher(html.toString());
                if (m.find()) {
                    extractedTitle = m.group(1).trim();
                }

                if (extractedTitle.endsWith(" - YouTube")) {
                    extractedTitle = extractedTitle.substring(0, extractedTitle.length() - 10);
                }

                extractedTitle = extractedTitle.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");

            } catch (Exception e) {
                e.printStackTrace();
            }

            final String finalTitle = extractedTitle;
            runOnUiThread(() -> {
                saveLinkData(categoryName, finalTitle, urlStr);

                if (!categoryName.equals("모두보기")) {
                    saveLinkData("모두보기", finalTitle, urlStr);
                }

                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
                loadLinksFromStorage("모두보기");
                Toast.makeText(MainActivity.this, "성공적으로 보관함에 추가되었습니다!", Toast.LENGTH_SHORT).show();

                finish();
            });
        }).start();
    }

    private void loadLinksFromStorage(String categoryName) {
        SharedPreferences prefs = getSharedPreferences("AppLinks", MODE_PRIVATE);
        String json = prefs.getString(categoryName, "[]");
        try {
            tipList.clear();
            JSONArray jsonArray = new JSONArray(json);
            for (int i = 0; i < jsonArray.length(); i++) {
                tipList.add(jsonArray.getJSONObject(i));
            }
            tipAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void saveCategoriesToStorage() {
        SharedPreferences sharedPreferences = getSharedPreferences("AppSettings", MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        try {
            JSONArray jsonArray = new JSONArray();
            int childCount = categoryContainer.getChildCount();
            for (int i = 2; i < childCount; i++) {
                View catView = categoryContainer.getChildAt(i);
                TextView tvName = catView.findViewById(R.id.tvCategoryName);
                CardView cardView = catView.findViewById(R.id.btnCategoryCard);

                JSONObject categoryObj = new JSONObject();
                categoryObj.put("name", tvName.getText().toString());
                categoryObj.put("color", cardView.getCardBackgroundColor().getDefaultColor());
                jsonArray.put(categoryObj);
            }
            editor.putString("SavedCategories", jsonArray.toString());
            editor.apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadCategoriesFromStorage() {
        SharedPreferences sharedPreferences = getSharedPreferences("AppSettings", MODE_PRIVATE);
        String json = sharedPreferences.getString("SavedCategories", "[]");
        try {
            JSONArray jsonArray = new JSONArray(json);
            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject categoryObj = jsonArray.getJSONObject(i);
                addNewCategory(categoryObj.getString("name"), categoryObj.getInt("color"));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void sortCategories() {
        int childCount = categoryContainer.getChildCount();
        if (childCount <= 2) return;
        List<View> dynamicCategories = new ArrayList<>();
        for (int i = 2; i < childCount; i++) {
            dynamicCategories.add(categoryContainer.getChildAt(i));
        }
        Collections.sort(dynamicCategories, (v1, v2) -> {
            TextView tv1 = v1.findViewById(R.id.tvCategoryName);
            TextView tv2 = v2.findViewById(R.id.tvCategoryName);
            if (isAscending) return tv1.getText().toString().compareToIgnoreCase(tv2.getText().toString());
            else return tv2.getText().toString().compareToIgnoreCase(tv1.getText().toString());
        });
        categoryContainer.removeViews(2, childCount - 2);
        for (View view : dynamicCategories) categoryContainer.addView(view);
        isAscending = !isAscending;
        saveCategoriesToStorage();
    }

    private void showAddCategoryDialog() {
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_category, null);
        EditText etCategoryName = dialogView.findViewById(R.id.etCategoryName);
        View viewSelectedColor = dialogView.findViewById(R.id.viewSelectedColor);
        Button btnPickColor = dialogView.findViewById(R.id.btnPickColor);
        selectedColor = Color.parseColor("#4CAF50");
        viewSelectedColor.setBackgroundColor(selectedColor);
        btnPickColor.setOnClickListener(v -> {
            AmbilWarnaDialog colorPicker = new AmbilWarnaDialog(MainActivity.this, selectedColor, new AmbilWarnaDialog.OnAmbilWarnaListener() {
                @Override
                public void onCancel(AmbilWarnaDialog dialog) {}
                @Override
                public void onOk(AmbilWarnaDialog dialog, int color) {
                    selectedColor = color;
                    viewSelectedColor.setBackgroundColor(selectedColor);
                }
            });
            colorPicker.show();
        });
        new AlertDialog.Builder(this)
                .setTitle("새 카테고리 추가")
                .setView(dialogView)
                .setPositiveButton("추가", (dialog, which) -> {
                    String name = etCategoryName.getText().toString();
                    if (!name.trim().isEmpty()) addNewCategory(name, selectedColor);
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void addNewCategory(String name, int color) {
        View categoryView = getLayoutInflater().inflate(R.layout.layout_category, categoryContainer, false);
        CardView btnCategoryCard = categoryView.findViewById(R.id.btnCategoryCard);
        TextView tvCategoryName = categoryView.findViewById(R.id.tvCategoryName);
        ImageButton btnDeleteCategory = categoryView.findViewById(R.id.btnDeleteCategory);
        RecyclerView recyclerCategory = categoryView.findViewById(R.id.recyclerCategory);

        tvCategoryName.setText(name);
        btnCategoryCard.setCardBackgroundColor(color);

        List<JSONObject> catTipList = new ArrayList<>();
        recyclerCategory.setLayoutManager(new LinearLayoutManager(this));
        TipAdapter catTipAdapter = new TipAdapter(catTipList, name);
        recyclerCategory.setAdapter(catTipAdapter);

        SharedPreferences prefs = getSharedPreferences("AppLinks", MODE_PRIVATE);
        String json = prefs.getString(name, "[]");
        try {
            JSONArray jsonArray = new JSONArray(json);
            for (int i = 0; i < jsonArray.length(); i++) {
                catTipList.add(jsonArray.getJSONObject(i));
            }
            catTipAdapter.notifyDataSetChanged();
        } catch (Exception e) {
            e.printStackTrace();
        }

        btnCategoryCard.setOnClickListener(v -> {
            if (recyclerCategory.getVisibility() == View.GONE) recyclerCategory.setVisibility(View.VISIBLE);
            else recyclerCategory.setVisibility(View.GONE);
        });

        btnDeleteCategory.setOnClickListener(v -> new AlertDialog.Builder(MainActivity.this)
                .setTitle("카테고리 삭제")
                .setMessage("'" + name + "' 카테고리를 삭제하시겠습니까?")
                .setPositiveButton("삭제", (dialog, which) -> {
                    categoryContainer.removeView(categoryView);
                    saveCategoriesToStorage();
                })
                .setNegativeButton("취소", null)
                .show());

        categoryContainer.addView(categoryView);
        saveCategoriesToStorage();
    }

    private void showSettingsScreen() {
        SharedPreferences sharedPreferences = getSharedPreferences("AppSettings", MODE_PRIVATE);
        boolean isDarkMode = sharedPreferences.getBoolean("DarkMode", false);
        Switch switchDarkMode = new Switch(MainActivity.this);
        switchDarkMode.setText("🌙 다크 모드 켜기");
        switchDarkMode.setTextSize(18);
        switchDarkMode.setChecked(isDarkMode);
        LinearLayout layout = new LinearLayout(MainActivity.this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(70, 50, 70, 10);
        layout.addView(switchDarkMode);
        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("DarkMode", isChecked);
            editor.apply();
            if (isChecked) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        });
        new AlertDialog.Builder(MainActivity.this).setTitle("⚙️ 설정").setView(layout).setPositiveButton("닫기", null).show();
    }

    private void showLinkSaveBar(String savedLink) {
        Dialog bottomDialog = new Dialog(MainActivity.this);

        int orientation = getResources().getConfiguration().orientation;
        boolean isPortrait = (orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT);

        int dp10 = (int) (10 * getResources().getDisplayMetrics().density);
        int dp20 = (int) (20 * getResources().getDisplayMetrics().density);

        LinearLayout bottomBarLayout = new LinearLayout(MainActivity.this);
        bottomBarLayout.setOrientation(isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        bottomBarLayout.setPadding(dp20, dp20, dp20, dp20);

        SharedPreferences prefs = getSharedPreferences("AppSettings", MODE_PRIVATE);
        if(prefs.getBoolean("DarkMode", false)) bottomBarLayout.setBackgroundColor(Color.parseColor("#333333"));
        else bottomBarLayout.setBackgroundColor(Color.parseColor("#EEEEEE"));

        Button btnQuickSave = new Button(MainActivity.this);
        btnQuickSave.setText(isPortrait ? "모두보기에 저장" : "X");

        LinearLayout.LayoutParams quickParams = new LinearLayout.LayoutParams(
                isPortrait ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        if (isPortrait) quickParams.setMargins(0, 0, 0, dp20);
        else quickParams.setMargins(0, 0, dp10, 0);
        btnQuickSave.setLayoutParams(quickParams);

        btnQuickSave.setOnClickListener(v -> {
            btnQuickSave.setEnabled(false);
            Toast.makeText(MainActivity.this, "영상의 실제 제목을 가져오는 중...", Toast.LENGTH_SHORT).show();
            fetchTitleAndSave("모두보기", savedLink, bottomDialog);
        });

        View scrollContainer;
        LinearLayout categoryListLayout = new LinearLayout(MainActivity.this);
        categoryListLayout.setOrientation(isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);

        if (isPortrait) {
            ScrollView scrollView = new ScrollView(MainActivity.this);
            scrollContainer = scrollView;
        } else {
            HorizontalScrollView horizontalScrollView = new HorizontalScrollView(MainActivity.this);
            scrollContainer = horizontalScrollView;
        }

        // 🌟 수정됨: 카테고리가 많을 때 스크롤 영역이 화면을 밀어내지 않고 압축되도록 가중치와 높이를 조정했습니다.
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                isPortrait ? ViewGroup.LayoutParams.MATCH_PARENT : 0,
                isPortrait ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT,
                1.0f);
        scrollContainer.setLayoutParams(scrollParams);

        int childCount = categoryContainer.getChildCount();
        for(int i = 2; i < childCount; i++) {
            View catView = categoryContainer.getChildAt(i);
            TextView tvName = catView.findViewById(R.id.tvCategoryName);
            String catName = tvName.getText().toString();
            Button btnCat = new Button(MainActivity.this);
            btnCat.setText(catName);

            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    isPortrait ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);

            if (isPortrait) btnParams.setMargins(0, 0, 0, dp10);
            else btnParams.setMargins(0, 0, dp10, 0);
            btnCat.setLayoutParams(btnParams);

            btnCat.setOnClickListener(v -> {
                btnCat.setEnabled(false);
                Toast.makeText(MainActivity.this, "영상의 실제 제목을 가져오는 중...", Toast.LENGTH_SHORT).show();
                fetchTitleAndSave(catName, savedLink, bottomDialog);
            });
            categoryListLayout.addView(btnCat);
        }

        if (isPortrait) {
            ((ScrollView)scrollContainer).addView(categoryListLayout);
        } else {
            ((HorizontalScrollView)scrollContainer).addView(categoryListLayout);
        }

        Button btnCancel = new Button(MainActivity.this);
        btnCancel.setText("❌ 취소");
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                isPortrait ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        if (isPortrait) cancelParams.setMargins(0, dp20, 0, 0);
        else cancelParams.setMargins(dp10, 0, 0, 0);
        btnCancel.setLayoutParams(cancelParams);

        btnCancel.setOnClickListener(v -> {
            bottomDialog.dismiss();
            finish();
        });

        bottomBarLayout.addView(btnQuickSave);
        bottomBarLayout.addView(scrollContainer);
        bottomBarLayout.addView(btnCancel);

        bottomDialog.setContentView(bottomBarLayout);
        Window window = bottomDialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.BOTTOM);
            // 🌟 팝업이 전체 화면을 넘어가지 않도록 최대 높이 제약을 걸어주는 안전장치
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        bottomDialog.show();
    }

    private void openVideoInApp(String url) {
        Dialog videoDialog = new Dialog(MainActivity.this);

        android.widget.FrameLayout dialogLayout = new android.widget.FrameLayout(MainActivity.this);
        dialogLayout.setBackgroundColor(Color.BLACK);

        WebView webView = new WebView(MainActivity.this);
        android.widget.FrameLayout.LayoutParams webViewParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        webView.setLayoutParams(webViewParams);

        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);
        webSettings.setLoadWithOverviewMode(true);
        webSettings.setUseWideViewPort(true);

        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl(url);

        Button btnClose = new Button(MainActivity.this);
        btnClose.setText("X 닫기");
        btnClose.setTextSize(18f);
        btnClose.setTextColor(Color.WHITE);
        btnClose.setBackgroundColor(Color.parseColor("#CC000000"));
        btnClose.setPadding(60, 30, 60, 30);

        android.widget.FrameLayout.LayoutParams btnParams = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.gravity = Gravity.BOTTOM | Gravity.END;
        btnParams.setMargins(0, 0, 50, 50);
        btnClose.setLayoutParams(btnParams);

        btnClose.setOnClickListener(v -> videoDialog.dismiss());

        dialogLayout.addView(webView);
        dialogLayout.addView(btnClose);

        videoDialog.setContentView(dialogLayout);
        Window window = videoDialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        videoDialog.show();
    }

    public class TipAdapter extends RecyclerView.Adapter<TipAdapter.TipViewHolder> {
        private List<JSONObject> tips;
        private String assignedCategory;

        public TipAdapter(List<JSONObject> tips, String assignedCategory) {
            this.tips = tips;
            this.assignedCategory = assignedCategory;
        }

        @NonNull
        @Override
        public TipViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tip, parent, false);
            return new TipViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull TipViewHolder holder, int position) {
            JSONObject tipObj = tips.get(position);
            try {
                String title = tipObj.getString("title");
                String url = tipObj.getString("url");
                holder.itemTitle.setText(title);

                SharedPreferences prefs = MainActivity.this.getSharedPreferences("AppSettings", MODE_PRIVATE);
                if (prefs.getBoolean("DarkMode", false)) {
                    holder.itemTitle.setTextColor(Color.WHITE);
                } else {
                    holder.itemTitle.setTextColor(Color.BLACK);
                }

                holder.itemView.setOnClickListener(v -> {
                    openVideoInApp(url);
                });

                holder.deleteButton.setOnClickListener(v -> {
                    tips.remove(position);
                    notifyItemRemoved(position);
                    notifyItemRangeChanged(position, tips.size());

                    SharedPreferences appPrefs = getSharedPreferences("AppLinks", MODE_PRIVATE);
                    JSONArray updatedArray = new JSONArray();
                    for (JSONObject obj : tips) {
                        updatedArray.put(obj);
                    }
                    appPrefs.edit().putString(assignedCategory, updatedArray.toString()).apply();
                    Toast.makeText(MainActivity.this, "삭제되었습니다.", Toast.LENGTH_SHORT).show();
                });

                holder.shareButton.setOnClickListener(v -> {
                    try {
                        String shareTitle = tipObj.getString("title");
                        String shareUrl = tipObj.getString("url");

                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("text/plain");
                        String textToSend = shareTitle + "\n" + shareUrl;
                        shareIntent.putExtra(Intent.EXTRA_TEXT, textToSend);

                        MainActivity.this.startActivity(Intent.createChooser(shareIntent, "어떤 앱으로 공유할까요?"));
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });

            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        @Override
        public int getItemCount() {
            return tips.size();
        }

        public class TipViewHolder extends RecyclerView.ViewHolder {
            TextView itemTitle;
            ImageButton shareButton, deleteButton;

            public TipViewHolder(@NonNull View itemView) {
                super(itemView);
                itemTitle = itemView.findViewById(R.id.itemTitle);
                shareButton = itemView.findViewById(R.id.shareButton);
                deleteButton = itemView.findViewById(R.id.deleteButton);
            }
        }
    }
}