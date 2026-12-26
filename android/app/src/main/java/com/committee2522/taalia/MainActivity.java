package com.committee2522.taalia;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.DownloadListener;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends AppCompatActivity {
    private static File lastSavedPdfFile;
    private static final int REQ_AUDIO = 1001;
    private static final int REQ_STORAGE = 1002;
    private WebView webView;
    private PermissionRequest pendingPermissionRequest;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);

        webView.addJavascriptInterface(new TaaliaBridge(), "TaaliaBridge");

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                if (url != null && url.startsWith("data:")) {
                    try {
                        String[] parts = url.split(",", 2);
                        if (parts.length == 2) {
                            String meta = parts[0];
                            String ext = meta.contains("png") ? "png" : (meta.contains("pdf") ? "pdf" : (meta.contains("word") || meta.contains("doc") ? "doc" : "bin"));
                            String resolvedMime = meta.contains("png") ? "image/png" : (meta.contains("pdf") ? "application/pdf" : "application/msword");
                            new TaaliaBridge().saveBase64File("taalia_2522." + ext, resolvedMime, parts[1]);
                        }
                    } catch (Exception e) {
                        runOnUiThread(() -> Toast.makeText(MainActivity.this, "تعذر حفظ الملف: " + e.getMessage(), Toast.LENGTH_LONG).show());
                    }
                }
            }
        });

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    pendingPermissionRequest = request;
                    ActivityCompat.requestPermissions(
                            MainActivity.this,
                            new String[]{Manifest.permission.RECORD_AUDIO},
                            REQ_AUDIO
                    );
                } else {
                    request.grant(request.getResources());
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                MainActivity.this.filePathCallback = filePathCallback;
                return false;
            }
        });

        webView.loadUrl("https://shadowofdeath99.github.io/taalia/");
    }

    public class TaaliaBridge {
        @JavascriptInterface
        public void saveBase64File(String fileName, String mimeType, String base64Data) {
            try {
                String cleanBase64 = base64Data.contains(",") ? base64Data.substring(base64Data.indexOf(",") + 1) : base64Data;
                byte[] bytes = Base64.decode(cleanBase64, Base64.DEFAULT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    values.put(MediaStore.Downloads.MIME_TYPE, mimeType != null ? mimeType : "application/octet-stream");
                    values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Taalia2522");

                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri == null) throw new IllegalStateException("MediaStore insert failed");
                    try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                        out.write(bytes);
                    }
                } else {
                    if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions(MainActivity.this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
                    }
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Taalia2522");
                    if (!dir.exists()) dir.mkdirs();
                    File file = new File(dir, fileName);
                    try (FileOutputStream out = new FileOutputStream(file)) {
                        out.write(bytes);
                    }
                }

                runOnUiThread(() -> Toast.makeText(MainActivity.this, "تم الحفظ في التنزيلات: " + fileName, Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "فشل الحفظ: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_AUDIO && pendingPermissionRequest != null) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingPermissionRequest.grant(pendingPermissionRequest.getResources());
            } else {
                pendingPermissionRequest.deny();
            }
            pendingPermissionRequest = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

        @JavascriptInterface
        public void shareLastPdfToWhatsApp(String phone, String text) {
            runOnUiThread(() -> {
                try {
                    File target = lastSavedPdfFile;
                    if (target == null || !target.exists()) {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Taalia_2522");
                        if (dir.exists()) {
                            File[] pdfs = dir.listFiles((d, n) -> n.toLowerCase().endsWith(".pdf"));
                            if (pdfs != null && pdfs.length > 0) {
                                java.util.Arrays.sort(pdfs, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                                target = pdfs[0];
                            }
                        }
                    }

                    String cleanPhone = (phone == null) ? "" : phone.replaceAll("[^0-9]", "");
                    if (cleanPhone.startsWith("0") && cleanPhone.length() == 11) {
                        cleanPhone = "2" + cleanPhone;
                    }

                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("application/pdf");
                    if (text != null && !text.isEmpty()) {
                        send.putExtra(Intent.EXTRA_TEXT, text);
                    }
                    if (target != null && target.exists()) {
                        Uri uri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            target
                        );
                        send.putExtra(Intent.EXTRA_STREAM, uri);
                        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    }
                    if (!cleanPhone.isEmpty()) {
                        send.putExtra("jid", cleanPhone + "@s.whatsapp.net");
                    }

                    Intent waIntent = new Intent(send);
                    waIntent.setPackage("com.whatsapp");
                    if (waIntent.resolveActivity(getPackageManager()) != null) {
                        startActivity(waIntent);
                    } else {
                        startActivity(Intent.createChooser(send, "إرسال ملف PDF"));
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }

        @JavascriptInterface
        public String mergePdfFilesBase64(String jsonArrayOfB64) {
            try {
                JSONArray arr = new JSONArray(jsonArrayOfB64);
                PdfDocument outDoc = new PdfDocument();
                int pageCounter = 1;

                for (int i = 0; i < arr.length(); i++) {
                    String b64 = arr.optString(i, "");
                    if (b64.isEmpty()) continue;
                    byte[] bytes = Base64.decode(b64, Base64.DEFAULT);

                    File tmp = File.createTempFile("taalia_merge_" + i + "_", ".pdf", getCacheDir());
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(bytes);
                    }

                    try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY);
                         PdfRenderer renderer = new PdfRenderer(pfd)) {
                        int count = renderer.getPageCount();
                        for (int pIdx = 0; pIdx < count; pIdx++) {
                            try (PdfRenderer.Page page = renderer.openPage(pIdx)) {
                                int w = page.getWidth();
                                int h = page.getHeight();
                                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                                bmp.eraseColor(android.graphics.Color.WHITE);
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT);

                                PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(w, h, pageCounter++).create();
                                PdfDocument.Page outPage = outDoc.startPage(pageInfo);
                                Canvas canvas = outPage.getCanvas();
                                canvas.drawBitmap(bmp, 0f, 0f, null);
                                outDoc.finishPage(outPage);
                                bmp.recycle();
                            }
                        }
                    } finally {
                        tmp.delete();
                    }
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                outDoc.writeTo(baos);
                outDoc.close();

                byte[] mergedBytes = baos.toByteArray();
                File outDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Taalia_2522");
                if (!outDir.exists()) outDir.mkdirs();
                File mergedFile = new File(outDir, "تعلية_الفريق_مجمع.pdf");
                try (FileOutputStream fos = new FileOutputStream(mergedFile)) {
                    fos.write(mergedBytes);
                }
                lastSavedPdfFile = mergedFile;
                return Base64.encodeToString(mergedBytes, Base64.NO_WRAP);
            } catch (Exception e) {
                e.printStackTrace();
                return "";
            }
        }

        @JavascriptInterface
        public void printBase64Pdf(String fileName, String base64Data) {
            runOnUiThread(() -> {
                try {
                    byte[] pdfBytes = Base64.decode(base64Data, Base64.DEFAULT);
                    File outDir = new File(getCacheDir(), "print");
                    if (!outDir.exists()) outDir.mkdirs();
                    File file = new File(outDir, (fileName == null || fileName.isEmpty()) ? "taalia_print.pdf" : fileName);
                    try (FileOutputStream fos = new FileOutputStream(file)) {
                        fos.write(pdfBytes);
                    }

                    PrintManager printManager = (PrintManager) getSystemService(PRINT_SERVICE);
                    if (printManager == null) return;
                    PrintDocumentAdapter adapter = new PrintDocumentAdapter() {
                        @Override
                        public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                             android.os.CancellationSignal cancellationSignal,
                                             LayoutResultCallback callback, android.os.Bundle extras) {
                            if (cancellationSignal.isCanceled()) {
                                callback.onLayoutCancelled();
                                return;
                            }
                            PrintDocumentInfo info = new PrintDocumentInfo.Builder(file.getName())
                                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                                    .build();
                            callback.onLayoutFinished(info, true);
                        }

                        @Override
                        public void onWrite(android.print.PageRange[] pages, ParcelFileDescriptor destination,
                                            android.os.CancellationSignal cancellationSignal,
                                            WriteResultCallback callback) {
                            try (InputStream in = new java.io.FileInputStream(file);
                                 OutputStream out = new FileOutputStream(destination.getFileDescriptor())) {
                                byte[] buf = new byte[8192];
                                int len;
                                while ((len = in.read(buf)) > 0) {
                                    out.write(buf, 0, len);
                                }
                                callback.onWriteFinished(new android.print.PageRange[]{android.print.PageRange.ALL_PAGES});
                            } catch (Exception e) {
                                callback.onWriteFailed(e.getMessage());
                            }
                        }
                    };
                    printManager.print(file.getName(), adapter, new PrintAttributes.Builder().build());
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }

}
