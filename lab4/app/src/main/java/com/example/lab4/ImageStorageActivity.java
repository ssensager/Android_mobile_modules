package com.example.lab4;

import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Экран просмотра локального хранилища сжатых изображений (files/images).
 * Показываю путь папки, размер и разрешение каждого JPEG-файла; по клику открываю зум или внешний просмотр.
 */
public class ImageStorageActivity extends AppCompatActivity {

    private static final class StoredImageEntry {
        final File file;
        final long sizeKb;
        final int width;
        final int height;

        StoredImageEntry(File file, long sizeKb, int width, int height) {
            this.file = file;
            this.sizeKb = sizeKb;
            this.width = width;
            this.height = height;
        }
    }

    private TextView tvStorageSummary;
    private TextView tvStoragePath;
    private RecyclerView rvStorageFiles;
    private TextView tvStorageEmpty;

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final List<StoredImageEntry> entries = new ArrayList<>();
    private StorageAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_image_storage);

        View root = findViewById(R.id.storageRoot);
        View header = findViewById(R.id.storageHeader);
        tvStorageSummary = findViewById(R.id.tvStorageSummary);
        tvStoragePath = findViewById(R.id.tvStoragePath);
        rvStorageFiles = findViewById(R.id.rvStorageFiles);
        tvStorageEmpty = findViewById(R.id.tvStorageEmpty);

        int baseHeaderTop = header.getPaddingTop();
        int baseRvBottom = rvStorageFiles.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(
                    header.getPaddingLeft(),
                    baseHeaderTop + bars.top,
                    header.getPaddingRight(),
                    header.getPaddingBottom()
            );
            rvStorageFiles.setPadding(
                    rvStorageFiles.getPaddingLeft(),
                    rvStorageFiles.getPaddingTop(),
                    rvStorageFiles.getPaddingRight(),
                    baseRvBottom + bars.bottom
            );
            return insets;
        });

        findViewById(R.id.btnStorageBack).setOnClickListener(v -> finish());

        adapter = new StorageAdapter();
        rvStorageFiles.setLayoutManager(new LinearLayoutManager(this));
        rvStorageFiles.setAdapter(adapter);

        loadStorageFiles();
    }

    private void loadStorageFiles() {
        File dir = ImageCompressor.getImagesDir(this);
        tvStoragePath.setText(dir.getAbsolutePath());

        ioExecutor.execute(() -> {
            File[] rawFiles = dir.listFiles(file -> file.isFile() && file.length() > 0L);
            List<StoredImageEntry> loaded = new ArrayList<>();
            long totalKb = 0L;

            if (rawFiles != null) {
                Arrays.sort(rawFiles, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                for (File f : rawFiles) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inJustDecodeBounds = true;
                    BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
                    long kb = Math.max(1L, (f.length() + 1023L) / 1024L);
                    totalKb += kb;
                    loaded.add(new StoredImageEntry(f, kb, Math.max(0, opts.outWidth), Math.max(0, opts.outHeight)));
                }
            }

            final long finalTotalKb = totalKb;
            runOnUiThread(() -> {
                entries.clear();
                entries.addAll(loaded);
                adapter.notifyDataSetChanged();
                tvStorageSummary.setText(getString(R.string.storage_summary_format, entries.size(), finalTotalKb));
                boolean empty = entries.isEmpty();
                rvStorageFiles.setVisibility(empty ? View.GONE : View.VISIBLE);
                tvStorageEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void openWithExternalViewer(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "image/jpeg");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, file.getName()));
        } catch (Exception e) {
            Toast.makeText(this, R.string.storage_open_error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdown();
    }

    private final class StorageAdapter extends RecyclerView.Adapter<StorageAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_storage_image, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            StoredImageEntry entry = entries.get(position);
            holder.tvName.setText(entry.file.getName());
            holder.tvMeta.setText(getString(
                    R.string.storage_file_meta_format,
                    entry.sizeKb,
                    entry.width,
                    entry.height
            ));
            Glide.with(holder.ivThumb)
                    .load(entry.file)
                    .placeholder(R.drawable.placeholder_plant)
                    .centerCrop()
                    .into(holder.ivThumb);

            holder.itemView.setOnClickListener(v -> {
                Intent zoom = new Intent(ImageStorageActivity.this, ZoomImageActivity.class);
                zoom.putExtra(ZoomImageActivity.EXTRA_IMAGE_PATH, entry.file.getAbsolutePath());
                zoom.putExtra(ZoomImageActivity.EXTRA_TITLE, entry.file.getName());
                startActivity(zoom);
            });
            holder.btnShare.setOnClickListener(v -> openWithExternalViewer(entry.file));
        }

        @Override
        public int getItemCount() {
            return entries.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView ivThumb;
            final TextView tvName;
            final TextView tvMeta;
            final View btnShare;

            Holder(@NonNull View itemView) {
                super(itemView);
                ivThumb = itemView.findViewById(R.id.ivStorageThumb);
                tvName = itemView.findViewById(R.id.tvStorageFileName);
                tvMeta = itemView.findViewById(R.id.tvStorageFileMeta);
                btnShare = itemView.findViewById(R.id.btnStorageShare);
            }
        }
    }
}
