package com.xiaofanqie.hunxiao;

import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.net.Uri;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import com.getcapacitor.BridgeActivity;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {
    
    // Coordinates static cache for native processing
    private static int[] cachedCoords = null;
    private static int cachedW = 0;
    private static int cachedH = 0;

    private static synchronized int[] getCoordsJava(int width, int height) {
        if (cachedCoords != null && cachedW == width && cachedH == height) {
            return cachedCoords;
        }
        cachedCoords = null; // Free memory
        cachedCoords = z(width, height);
        cachedW = width;
        cachedH = height;
        return cachedCoords;
    }

    private static int floorDiv2(int x) {
        return (x >= 0) ? (x / 2) : ((x - 1) / 2);
    }

    private static int p(int t, int n, int e_val, int o, int c, int a, int[] e, int idx) {
        int m = Math.abs(e_val + o);
        int l = Math.abs(c + a);
        int u = Integer.compare(e_val, 0);
        int d = Integer.compare(o, 0);
        int L = Integer.compare(c, 0);
        int s = Integer.compare(a, 0);
        
        if (l == 1) {
            for (int M = 0; M < m; M++) {
                e[idx++] = (n << 16) | t;
                t += u;
                n += d;
            }
            return idx;
        }
        if (m == 1) {
            for (int M = 0; M < l; M++) {
                e[idx++] = (n << 16) | t;
                t += L;
                n += s;
            }
            return idx;
        }
        
        int h = floorDiv2(e_val);
        int g = floorDiv2(o);
        int i = floorDiv2(c);
        int f = floorDiv2(a);
        
        int S = Math.abs(h + g);
        int _val = Math.abs(i + f);
        
        if (2 * m > 3 * l) {
            if (S % 2 != 0 && m > 2) {
                h += u;
                g += d;
            }
            idx = p(t, n, h, g, c, a, e, idx);
            idx = p(t + h, n + g, e_val - h, o - g, c, a, e, idx);
        } else {
            if (_val % 2 != 0 && l > 2) {
                i += L;
                f += s;
            }
            idx = p(t, n, i, f, h, g, e, idx);
            idx = p(t + i, n + f, e_val, o, c - i, a - f, e, idx);
            idx = p(t + (e_val - u) + (i - L), n + (o - d) + (f - s), -i, -f, -(e_val - h), -(o - g), e, idx);
        }
        return idx;
    }

    private static int[] z(int t, int n) {
        int[] e = new int[t * n];
        if (t >= n) {
            p(0, 0, t, 0, 0, n, e, 0);
        } else {
            p(0, 0, 0, n, t, 0, e, 0);
        }
        return e;
    }

    // Helper to clean up old temp shared image files from the cache directory
    private void cleanShareCache() {
        try {
            java.io.File cacheDir = getCacheDir();
            if (cacheDir != null && cacheDir.exists()) {
                java.io.File[] files = cacheDir.listFiles();
                if (files != null) {
                    for (java.io.File file : files) {
                        if (file.isFile() && file.getName().startsWith("小番茄混淆_")) {
                            file.delete();
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        WebView webView = this.bridge.getWebView();
        if (webView != null) {
            webView.addJavascriptInterface(new Object() {
                @JavascriptInterface
                public String getSystemColors() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        try {
                            int accent = getColor(android.R.color.system_accent1_500);
                            int accentDark = getColor(android.R.color.system_accent1_700);
                            int neutralBg = getColor(android.R.color.system_neutral1_50);
                            int neutralSurface = getColor(android.R.color.system_neutral1_100);
                            
                            String accentHex = String.format("#%06X", (0xFFFFFF & accent));
                            String accentDarkHex = String.format("#%06X", (0xFFFFFF & accentDark));
                            String neutralBgHex = String.format("#%06X", (0xFFFFFF & neutralBg));
                            String neutralSurfaceHex = String.format("#%06X", (0xFFFFFF & neutralSurface));
                            
                            return String.format("{\"supported\":true,\"accent\":\"%s\",\"accentDark\":\"%s\",\"neutralBg\":\"%s\",\"neutralSurface\":\"%s\"}",
                                     accentHex, accentDarkHex, neutralBgHex, neutralSurfaceHex);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                    return "{\"supported\":false}";
                }

                @JavascriptInterface
                public void processImageNative(String base64Data, String mode, boolean isLossless, final int queueIndex) {
                    try {
                        byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inMutable = true;
                        Bitmap srcBitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length, options);
                        
                        if (srcBitmap == null) {
                            throw new Exception("Bitmap decoding failed");
                        }
                        
                        int width = srcBitmap.getWidth();
                        int height = srcBitmap.getHeight();
                        int totalPixels = width * height;
                        
                        int[] pixels = new int[totalPixels];
                        srcBitmap.getPixels(pixels, 0, width, 0, 0, width, height);
                        
                        int[] newPixels = new int[totalPixels];
                        int[] coords = getCoordsJava(width, height);
                        int goldenRatioShift = (int) Math.round(((Math.sqrt(5) - 1) / 2) * totalPixels);
                        
                        boolean isEnc = "enc".equalsIgnoreCase(mode);
                        
                        for (int s = 0; s < totalPixels; s++) {
                            int hVal = coords[s];
                            int gVal = coords[(s + goldenRatioShift) % totalPixels];
                            
                            int hX = hVal & 0xFFFF;
                            int hY = hVal >> 16;
                            int gX = gVal & 0xFFFF;
                            int gY = gVal >> 16;
                            
                            int i = hX + hY * width;
                            int f = gX + gY * width;
                            
                            if (isEnc) {
                                newPixels[f] = pixels[i];
                            } else {
                                newPixels[i] = pixels[f];
                            }
                        }
                        
                        Bitmap resultBitmap = Bitmap.createBitmap(newPixels, width, height, Bitmap.Config.ARGB_8888);
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        
                        if (isLossless) {
                            resultBitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        } else {
                            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out);
                        }
                        
                        byte[] resultBytes = out.toByteArray();
                        String resultBase64 = Base64.encodeToString(resultBytes, Base64.NO_WRAP);
                        
                        srcBitmap.recycle();
                        resultBitmap.recycle();
                        
                        runOnUiThread(() -> {
                            bridge.getWebView().evaluateJavascript("window.onProcessSuccess('" + resultBase64 + "', " + queueIndex + ")", null);
                        });
                        
                    } catch (Exception e) {
                        e.printStackTrace();
                        final String errorMsg = e.getMessage().replace("'", "\\'");
                        runOnUiThread(() -> {
                            bridge.getWebView().evaluateJavascript("window.onProcessFailed('" + errorMsg + "', " + queueIndex + ")", null);
                        });
                    }
                }

                @JavascriptInterface
                public void saveImageToGallery(String base64Data, String fileName) {
                    try {
                        byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                        ContentValues values = new ContentValues();
                        values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                        
                        String mimeType = fileName.endsWith(".png") ? "image/png" : "image/jpeg";
                        values.put(MediaStore.Images.Media.MIME_TYPE, mimeType);
                        
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES);
                            values.put(MediaStore.Images.Media.IS_PENDING, 1);
                        }
                        
                        Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                        Uri item = getContentResolver().insert(collection, values);
                        
                        if (item != null) {
                            try (OutputStream out = getContentResolver().openOutputStream(item)) {
                                out.write(decodedString);
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                values.clear();
                                values.put(MediaStore.Images.Media.IS_PENDING, 0);
                                getContentResolver().update(item, values, null, null);
                            }
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onSaveSuccess()", null);
                            });
                        } else {
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onSaveFailed('Uri creation failed')", null);
                            });
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        final String errorMsg = e.getMessage().replace("'", "\\'");
                        runOnUiThread(() -> {
                            bridge.getWebView().evaluateJavascript("window.onSaveFailed('" + errorMsg + "')", null);
                        });
                    }
                }

                @JavascriptInterface
                public void shareToApp(String base64Data, String fileName, String packageName) {
                    try {
                        cleanShareCache();
                        
                        byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                        java.io.File cacheDir = getCacheDir();
                        java.io.File shareFile = new java.io.File(cacheDir, fileName);
                        try (java.io.FileOutputStream out = new java.io.FileOutputStream(shareFile)) {
                            out.write(decodedString);
                        }
                        
                        Uri fileUri = androidx.core.content.FileProvider.getUriForFile(
                            MainActivity.this, 
                            "com.xiaofanqie.hunxiao.fileprovider", 
                            shareFile
                        );
                        
                        android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                        
                        String mimeType = fileName.endsWith(".png") ? "image/png" : "image/jpeg";
                        shareIntent.setType(mimeType);
                        shareIntent.putExtra(android.content.Intent.EXTRA_STREAM, fileUri);
                        shareIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        
                        shareIntent.setClipData(android.content.ClipData.newRawUri("", fileUri));
                        
                        String targetPackage = "";
                        if ("qq".equalsIgnoreCase(packageName)) {
                            targetPackage = "com.tencent.mobileqq";
                        } else if ("tg".equalsIgnoreCase(packageName)) {
                            targetPackage = "org.telegram.messenger";
                        }
                        
                        if (!targetPackage.isEmpty()) {
                            shareIntent.setPackage(targetPackage);
                        }
                        
                        try {
                            if (!targetPackage.isEmpty()) {
                                android.content.pm.PackageManager pm = getPackageManager();
                                if (shareIntent.resolveActivity(pm) == null) {
                                    android.content.Intent fallbackIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                                    fallbackIntent.setType(mimeType);
                                    fallbackIntent.putExtra(android.content.Intent.EXTRA_STREAM, fileUri);
                                    fallbackIntent.setClipData(android.content.ClipData.newRawUri("", fileUri));
                                    fallbackIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                    
                                    android.content.Intent chooser = android.content.Intent.createChooser(fallbackIntent, "分享图片");
                                    startActivity(chooser);
                                    runOnUiThread(() -> {
                                        bridge.getWebView().evaluateJavascript("window.onShareWarning('未检测到对应的应用，已为您打开通用分享')", null);
                                    });
                                    return;
                                }
                            }
                            if (targetPackage.isEmpty()) {
                                android.content.Intent chooser = android.content.Intent.createChooser(shareIntent, "分享图片");
                                startActivity(chooser);
                            } else {
                                startActivity(shareIntent);
                            }
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onShareSuccess()", null);
                            });
                        } catch (Exception ex) {
                            android.content.Intent fallbackIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                            fallbackIntent.setType(mimeType);
                            fallbackIntent.putExtra(android.content.Intent.EXTRA_STREAM, fileUri);
                            fallbackIntent.setClipData(android.content.ClipData.newRawUri("", fileUri));
                            fallbackIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            
                            android.content.Intent chooser = android.content.Intent.createChooser(fallbackIntent, "分享图片");
                            startActivity(chooser);
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onShareWarning('分享失败，已为您打开通用分享')", null);
                            });
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        final String errorMsg = e.getMessage().replace("'", "\\'");
                        runOnUiThread(() -> {
                            bridge.getWebView().evaluateJavascript("window.onShareFailed('" + errorMsg + "')", null);
                        });
                    }
                }

                @JavascriptInterface
                public void shareMultipleToApp(String base64Json, String fileNamesJson, String packageName) {
                    try {
                        cleanShareCache();
                        
                        org.json.JSONArray base64Array = new org.json.JSONArray(base64Json);
                        org.json.JSONArray namesArray = new org.json.JSONArray(fileNamesJson);
                        
                        if (base64Array.length() == 0) {
                            throw new Exception("No files to share");
                        }
                        
                        java.io.File cacheDir = getCacheDir();
                        java.util.ArrayList<Uri> fileUris = new java.util.ArrayList<>();
                        String mimeType = "image/jpeg"; // default
                        
                        for (int i = 0; i < base64Array.length(); i++) {
                            String base64Data = base64Array.getString(i);
                            String fileName = namesArray.getString(i);
                            
                            byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                            java.io.File shareFile = new java.io.File(cacheDir, fileName);
                            try (java.io.FileOutputStream out = new java.io.FileOutputStream(shareFile)) {
                                out.write(decodedString);
                            }
                            
                            Uri fileUri = androidx.core.content.FileProvider.getUriForFile(
                                MainActivity.this, 
                                "com.xiaofanqie.hunxiao.fileprovider", 
                                shareFile
                            );
                            fileUris.add(fileUri);
                            
                            if (i == 0) {
                                mimeType = fileName.endsWith(".png") ? "image/png" : "image/jpeg";
                            }
                        }
                        
                        android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE);
                        shareIntent.setType(mimeType);
                        shareIntent.putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, fileUris);
                        shareIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        
                        if (fileUris.size() > 0) {
                            android.content.ClipData clipData = android.content.ClipData.newRawUri("", fileUris.get(0));
                            for (int i = 1; i < fileUris.size(); i++) {
                                clipData.addItem(new android.content.ClipData.Item(fileUris.get(i)));
                            }
                            shareIntent.setClipData(clipData);
                        }
                        
                        String targetPackage = "";
                        if ("qq".equalsIgnoreCase(packageName)) {
                            targetPackage = "com.tencent.mobileqq";
                        } else if ("tg".equalsIgnoreCase(packageName)) {
                            targetPackage = "org.telegram.messenger";
                        }
                        
                        if (!targetPackage.isEmpty()) {
                            shareIntent.setPackage(targetPackage);
                        }
                        
                        try {
                            if (!targetPackage.isEmpty()) {
                                android.content.pm.PackageManager pm = getPackageManager();
                                if (shareIntent.resolveActivity(pm) == null) {
                                    android.content.Intent fallbackIntent = new android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE);
                                    fallbackIntent.setType(mimeType);
                                    fallbackIntent.putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, fileUris);
                                    if (fileUris.size() > 0) {
                                        android.content.ClipData clipData = android.content.ClipData.newRawUri("", fileUris.get(0));
                                        for (int i = 1; i < fileUris.size(); i++) {
                                            clipData.addItem(new android.content.ClipData.Item(fileUris.get(i)));
                                        }
                                        fallbackIntent.setClipData(clipData);
                                    }
                                    fallbackIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                    
                                    android.content.Intent chooser = android.content.Intent.createChooser(fallbackIntent, "分享图片");
                                    startActivity(chooser);
                                    runOnUiThread(() -> {
                                        bridge.getWebView().evaluateJavascript("window.onShareWarning('未检测到对应的应用，已为您打开通用分享')", null);
                                    });
                                    return;
                                }
                            }
                            if (targetPackage.isEmpty()) {
                                android.content.Intent chooser = android.content.Intent.createChooser(shareIntent, "分享图片");
                                startActivity(chooser);
                            } else {
                                startActivity(shareIntent);
                            }
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onShareSuccess()", null);
                            });
                        } catch (Exception ex) {
                            android.content.Intent fallbackIntent = new android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE);
                            fallbackIntent.setType(mimeType);
                            fallbackIntent.putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, fileUris);
                            if (fileUris.size() > 0) {
                                android.content.ClipData clipData = android.content.ClipData.newRawUri("", fileUris.get(0));
                                for (int i = 1; i < fileUris.size(); i++) {
                                    clipData.addItem(new android.content.ClipData.Item(fileUris.get(i)));
                                }
                                fallbackIntent.setClipData(clipData);
                            }
                            fallbackIntent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            
                            android.content.Intent chooser = android.content.Intent.createChooser(fallbackIntent, "分享图片");
                            startActivity(chooser);
                            runOnUiThread(() -> {
                                bridge.getWebView().evaluateJavascript("window.onShareWarning('分享失败，已为您打开通用分享')", null);
                            });
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        final String errorMsg = e.getMessage().replace("'", "\\'");
                        runOnUiThread(() -> {
                            bridge.getWebView().evaluateJavascript("window.onShareFailed('" + errorMsg + "')", null);
                        });
                    }
                }
            }, "NativeAndroid");
        }
    }
}
