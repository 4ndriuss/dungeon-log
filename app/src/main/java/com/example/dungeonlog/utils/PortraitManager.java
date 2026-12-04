package com.example.dungeonlog.utils;

import android.annotation.SuppressLint;
import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PortraitManager {

    public static final int PORTRAIT_SIZE_PX = 512;
    private static final int JPEG_QUALITY = 88;
    private static final String PORTRAITS_DIR = "portraits";
    private static final String FILE_PREFIX = "character_";
    private static final String FILE_EXTENSION = ".jpg";
    private static final String PENDING_PREFIX = "pending_";

    private static final int MAX_CACHE_KB = (int) Math.min(
            Math.max(4 * 1024L, Runtime.getRuntime().maxMemory() / 1024L / 8L),
            16 * 1024L
    );

    private static final LruCache<String, Bitmap> BITMAP_CACHE = new LruCache<>(MAX_CACHE_KB) {
        @Override
        protected int sizeOf(@NonNull String key, @NonNull Bitmap value) {
            return Math.max(1, value.getByteCount() / 1024);
        }
    };

    private PortraitManager() {
    }

    @NonNull
    public static String getPortraitFileName(int characterId) {
        return FILE_PREFIX + characterId + FILE_EXTENSION;
    }

    @NonNull
    public static File getPortraitDir(@NonNull Context context) {
        return new File(context.getFilesDir(), PORTRAITS_DIR);
    }

    @NonNull
    public static File getPortraitFile(@NonNull Context context, int characterId) {
        return new File(getPortraitDir(context), getPortraitFileName(characterId));
    }

    public static boolean hasPortrait(@NonNull Context context, int characterId) {
        if (characterId <= 0) {
            return false;
        }
        File file = getPortraitFile(context, characterId);
        return file.exists() && file.isFile() && file.length() > 0;
    }

    public static boolean savePortraitFromUri(
            @NonNull Context context,
            int characterId,
            @Nullable Uri sourceUri
    ) {
        if (characterId <= 0 || sourceUri == null) {
            return false;
        }
        File target = getPortraitFile(context, characterId);
        boolean saved = saveUriToFile(context, sourceUri, target);
        if (saved) {
            evictCacheForCharacter(characterId);
        }
        return saved;
    }

    @Nullable
    public static File savePendingPortraitFromUri(
            @NonNull Context context,
            @Nullable Uri sourceUri
    ) {
        if (sourceUri == null) {
            return null;
        }
        File dir = getPortraitDir(context);
        File pending = new File(dir, PENDING_PREFIX + UUID.randomUUID() + FILE_EXTENSION);
        if (saveUriToFile(context, sourceUri, pending)) {
            return pending;
        }
        return null;
    }

    public static boolean promotePendingPortrait(
            @NonNull Context context,
            @Nullable File pendingFile,
            int newCharacterId
    ) {
        if (pendingFile == null || !pendingFile.exists() || newCharacterId <= 0) {
            return false;
        }
        File target = getPortraitFile(context, newCharacterId);
        File parent = target.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return false;
        }
        if (target.equals(pendingFile)) {
            evictCacheForCharacter(newCharacterId);
            return true;
        }
        if (target.exists() && !target.delete()) {
            return false;
        }
        boolean renamed = pendingFile.renameTo(target);
        if (renamed) {
            evictCacheForCharacter(newCharacterId);
        }
        return renamed;
    }

    public static void deletePendingPortrait(@Nullable File pendingFile) {
        if (pendingFile != null && pendingFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            pendingFile.delete();
        }
    }

    public static boolean deletePortrait(@NonNull Context context, int characterId) {
        if (characterId <= 0) {
            return false;
        }
        evictCacheForCharacter(characterId);
        File file = getPortraitFile(context, characterId);
        if (!file.exists()) {
            return true;
        }
        return file.delete();
    }

    @Nullable
    public static Bitmap loadPortraitBitmap(@NonNull Context context, int characterId) {
        if (characterId <= 0) {
            return null;
        }
        File file = getPortraitFile(context, characterId);
        if (!file.exists() || !file.isFile()) {
            return null;
        }
        String cacheKey = characterId + ":" + file.lastModified();
        Bitmap cached = BITMAP_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap decoded = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (decoded != null) {
            BITMAP_CACHE.put(cacheKey, decoded);
        }
        return decoded;
    }

    @Nullable
    public static Bitmap loadFileBitmap(@Nullable File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return null;
        }
        return BitmapFactory.decodeFile(file.getAbsolutePath());
    }

    public static void bindPortrait(
            @NonNull Context context,
            int characterId,
            @Nullable String characterName,
            @NonNull ImageView imageView,
            @NonNull TextView monogramView
    ) {
        Bitmap bitmap = loadPortraitBitmap(context, characterId);
        bindPortraitBitmap(bitmap, characterName, imageView, monogramView);
    }

    public static void bindPortraitBitmap(
            @Nullable Bitmap bitmap,
            @Nullable String characterName,
            @NonNull ImageView imageView,
            @NonNull TextView monogramView
    ) {
        if (bitmap != null && !bitmap.isRecycled()) {
            imageView.setImageBitmap(bitmap);
            imageView.setVisibility(View.VISIBLE);
            monogramView.setVisibility(View.GONE);
        } else {
            imageView.setImageDrawable(null);
            imageView.setVisibility(View.GONE);
            monogramView.setText(getInitials(characterName));
            monogramView.setVisibility(View.VISIBLE);
        }
    }

    @NonNull
    public static String getInitials(@Nullable String characterName) {
        if (characterName == null) {
            return "?";
        }
        String trimmed = characterName.trim();
        if (trimmed.isEmpty()) {
            return "?";
        }
        List<String> tokens = new ArrayList<>();
        for (String raw : trimmed.split("\\s+")) {
            StringBuilder cleaned = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (Character.isLetterOrDigit(c)) {
                    cleaned.append(c);
                }
            }
            if (cleaned.length() > 0) {
                tokens.add(cleaned.toString());
            }
        }
        if (tokens.isEmpty()) {
            return "?";
        }
        if (tokens.size() == 1) {
            String word = tokens.get(0);
            String initials = word.length() >= 2 ? word.substring(0, 2) : word;
            return initials.toUpperCase(Locale.ROOT);
        }
        String first = tokens.get(0);
        String last = tokens.get(tokens.size() - 1);
        return ("" + first.charAt(0) + last.charAt(0)).toUpperCase(Locale.ROOT);
    }

    public static int computeSampleSize(int rawWidth, int rawHeight, int reqSize) {
        if (rawWidth <= 0 || rawHeight <= 0 || reqSize <= 0) {
            return 1;
        }
        int inSampleSize = 1;
        if (rawHeight > reqSize || rawWidth > reqSize) {
            int halfHeight = rawHeight / 2;
            int halfWidth = rawWidth / 2;
            while ((halfHeight / inSampleSize) >= reqSize && (halfWidth / inSampleSize) >= reqSize) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private static void evictCacheForCharacter(int characterId) {
        String prefix = characterId + ":";
        for (String key : BITMAP_CACHE.snapshot().keySet()) {
            if (key.startsWith(prefix)) {
                BITMAP_CACHE.remove(key);
            }
        }
    }

    private static boolean saveUriToFile(
            @NonNull Context context,
            @NonNull Uri sourceUri,
            @NonNull File targetFile
    ) {
        File dir = targetFile.getParentFile();
        if (dir == null) {
            return false;
        }
        if (!dir.exists() && !dir.mkdirs()) {
            return false;
        }

        Bitmap processed = decodeAndProcessPortrait(context.getContentResolver(), sourceUri);
        if (processed == null) {
            return false;
        }

        File tmpFile = new File(dir, targetFile.getName() + ".tmp." + UUID.randomUUID());
        try {
            try (FileOutputStream fos = new FileOutputStream(tmpFile)) {
                if (!processed.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)) {
                    deletePendingPortrait(tmpFile);
                    return false;
                }
                fos.flush();
            }
            if (targetFile.exists() && !targetFile.delete()) {
                deletePendingPortrait(tmpFile);
                return false;
            }
            if (!tmpFile.renameTo(targetFile)) {
                deletePendingPortrait(tmpFile);
                return false;
            }
            return true;
        } catch (Exception e) {
            deletePendingPortrait(tmpFile);
            return false;
        } finally {
            if (!processed.isRecycled()) {
                processed.recycle();
            }
        }
    }

    @Nullable
    private static Bitmap decodeAndProcessPortrait(
            @NonNull ContentResolver resolver,
            @NonNull Uri sourceUri
    ) {
        Bitmap decoded = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = resolver.openInputStream(sourceUri)) {
                if (is == null) {
                    return null;
                }
                BitmapFactory.decodeStream(is, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }

            int exifOrientation = readExifOrientation(resolver, sourceUri);

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, PORTRAIT_SIZE_PX);
            decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            try (InputStream is = resolver.openInputStream(sourceUri)) {
                if (is == null) {
                    return null;
                }
                decoded = BitmapFactory.decodeStream(is, null, decodeOpts);
            }
            if (decoded == null) {
                return null;
            }

            Bitmap oriented = applyExifOrientation(decoded, exifOrientation);
            if (oriented != decoded) {
                decoded.recycle();
            }
            decoded = oriented;

            int squareSize = Math.min(decoded.getWidth(), decoded.getHeight());
            if (squareSize <= 0) {
                decoded.recycle();
                return null;
            }
            int x = (decoded.getWidth() - squareSize) / 2;
            int y = (decoded.getHeight() - squareSize) / 2;
            Bitmap square = Bitmap.createBitmap(decoded, x, y, squareSize, squareSize);
            if (square != decoded) {
                decoded.recycle();
            }
            decoded = square;

            if (squareSize > PORTRAIT_SIZE_PX) {
                Bitmap scaled = Bitmap.createScaledBitmap(decoded, PORTRAIT_SIZE_PX, PORTRAIT_SIZE_PX, true);
                if (scaled != decoded) {
                    decoded.recycle();
                }
                decoded = scaled;
            }
            return decoded;
        } catch (Exception | OutOfMemoryError e) {
            if (decoded != null && !decoded.isRecycled()) {
                decoded.recycle();
            }
            return null;
        }
    }

    // minSdk is 24, where ExifInterface(InputStream) is built-in without adding androidx.exifinterface.
    @SuppressLint("ExifInterface")
    private static int readExifOrientation(@NonNull ContentResolver resolver, @NonNull Uri uri) {
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) {
                return android.media.ExifInterface.ORIENTATION_NORMAL;
            }
            android.media.ExifInterface exif = new android.media.ExifInterface(is);
            return exif.getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
            );
        } catch (IOException | RuntimeException e) {
            return android.media.ExifInterface.ORIENTATION_NORMAL;
        }
    }

    @NonNull
    @SuppressLint("ExifInterface")
    private static Bitmap applyExifOrientation(@NonNull Bitmap source, int orientation) {
        Matrix matrix = new Matrix();
        switch (orientation) {
            case android.media.ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90f);
                break;
            case android.media.ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180f);
                break;
            case android.media.ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270f);
                break;
            case android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.postScale(-1f, 1f);
                break;
            case android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.postScale(1f, -1f);
                break;
            case android.media.ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.postRotate(90f);
                matrix.postScale(-1f, 1f);
                break;
            case android.media.ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.postRotate(270f);
                matrix.postScale(-1f, 1f);
                break;
            default:
                return source;
        }
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
    }
}
