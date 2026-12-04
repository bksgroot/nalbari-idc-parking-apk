package in.gov.nalbari.parking;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.webkit.JavaScriptReplyProxy;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Collections;
import java.util.HashSet;

public class MainActivity extends AppCompatActivity {

    private static final String APP_URL =
            "https://script.google.com/macros/s/AKfycbwHa2rawm69P-rZGoYAg5aH4OPgs6Wyoheo8j0whtrjc8c9kPbzIFEFlxwVyK_hjhVN/exec";
    private static final int CAMERA_PERMISSION_REQ = 1001;

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraImageUri;
    private PermissionRequest pendingWebPermission;
    private JavaScriptReplyProxy pendingQrReplyProxy;

    private final ActivityResultLauncher<ScanOptions> nativeQrLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    if (pendingQrReplyProxy != null) {
                        pendingQrReplyProxy.postMessage(result.getContents());
                        pendingQrReplyProxy = null;
                    } else if (webView != null) {
                        String quoted = JSONObject.quote(result.getContents());
                        webView.post(() -> webView.evaluateJavascript(
                                "if(window.onNativeQrScanned){window.onNativeQrScanned(" + quoted + ");}",
                                null
                        ));
                    }
                } else {
                    pendingQrReplyProxy = null;
                }
            });

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (filePathCallback == null) return;
                Uri[] results = null;
                if (result.getResultCode() == RESULT_OK) {
                    Intent data = result.getData();
                    if (data != null && data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    } else if (data != null && data.getClipData() != null) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    } else if (cameraImageUri != null) {
                        results = new Uri[]{cameraImageUri};
                    }
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
                cameraImageUri = null;
            });

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        webView.addJavascriptInterface(new DownloadBridge(), "AndroidDownloader");

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(
                    webView,
                    "NalbariNative",
                    new HashSet<>(Collections.singletonList("*")),
                    (view, message, sourceOrigin, isMainFrame, replyProxy) -> {
                        try {
                            JSONObject obj = new JSONObject(message.getData());
                            String action = obj.optString("action", "");
                            if ("scanqr".equals(action)) {
                                pendingQrReplyProxy = replyProxy;
                                new DownloadBridge().openNativeQrScanner();
                            } else if ("saveBase64".equals(action)) {
                                saveDataUrl(
                                        obj.optString("dataUrl", ""),
                                        obj.optString("fileName", "Nalbari-Parking-File"),
                                        obj.optString("mimeType", "")
                                );
                            } else if ("sharePassImage".equals(action)) {
                                new DownloadBridge().sharePassImage(
                                        obj.optString("dataUrl", ""),
                                        obj.optString("fileName", "Parking-Pass.png"),
                                        obj.optString("title", ""),
                                        obj.optString("text", "")
                                );
                            }
                        } catch (Exception ignored) {
                        }
                    }
            );
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                String hideBannerJs =
                        "(function(){"
                        + "function hideGasBanner(){"
                        + "  var nodes=document.querySelectorAll('div,section,header');"
                        + "  for(var i=0;i<nodes.length;i++){"
                        + "    var t=(nodes[i].innerText||'');"
                        + "    if(t.indexOf('created by a Google Apps Script user')!==-1 && nodes[i].offsetHeight<160){"
                        + "      var closeBtn=nodes[i].querySelector('button,[role=button],svg,span');"
                        + "      if(closeBtn && (closeBtn.getAttribute('aria-label')||'').toLowerCase().indexOf('close')!==-1){closeBtn.click();}"
                        + "      nodes[i].style.display='none';"
                        + "    }"
                        + "  }"
                        + "  var ifr=document.getElementById('sandboxFrame')||document.querySelector('iframe');"
                        + "  if(ifr){ifr.style.top='0px';ifr.style.height='100vh';}"
                        + "}"
                        + "hideGasBanner();"
                        + "setTimeout(hideGasBanner,400);"
                        + "setTimeout(hideGasBanner,1200);"
                        + "})();";
                view.evaluateJavascript(hideBannerJs, null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
                if (host.endsWith("script.google.com")
                        || host.endsWith("script.googleusercontent.com")
                        || host.endsWith("accounts.google.com")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> {
                    if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.CAMERA)
                            == PackageManager.PERMISSION_GRANTED) {
                        request.grant(request.getResources());
                    } else {
                        pendingWebPermission = request;
                        ActivityCompat.requestPermissions(
                                MainActivity.this,
                                new String[]{Manifest.permission.CAMERA},
                                CAMERA_PERMISSION_REQ
                        );
                    }
                });
            }

            @Override
            public boolean onShowFileChooser(
                    WebView webView,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;

                Intent cameraIntent = null;
                try {
                    File photoFile = File.createTempFile("qr_", ".jpg", getCacheDir());
                    cameraImageUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            photoFile
                    );
                    Intent capture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    capture.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                    if (capture.resolveActivity(getPackageManager()) != null) {
                        cameraIntent = capture;
                    }
                } catch (Exception ignored) {
                    cameraImageUri = null;
                }

                Intent contentIntent = new Intent(Intent.ACTION_GET_CONTENT);
                contentIntent.addCategory(Intent.CATEGORY_OPENABLE);
                contentIntent.setType("*/*");

                if (fileChooserParams != null && fileChooserParams.isCaptureEnabled() && cameraIntent != null) {
                    fileChooserLauncher.launch(cameraIntent);
                    return true;
                }

                Intent chooser = Intent.createChooser(contentIntent, "Select File or Camera");
                if (cameraIntent != null) {
                    chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cameraIntent});
                }
                fileChooserLauncher.launch(chooser);
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimetype, long contentLength) {
                if (url != null && url.startsWith("data:")) {
                    saveDataUrl(url, "Nalbari-Parking-Pass.png", mimetype);
                } else if (url != null && url.startsWith("blob:")) {
                    String js = "fetch('" + url + "').then(r=>r.blob()).then(b=>{var rd=new FileReader();"
                            + "rd.onloadend=()=>AndroidDownloader.saveBase64(rd.result,'Nalbari-Parking-File','"
                            + (mimetype != null ? mimetype : "application/octet-stream") + "');"
                            + "rd.readAsDataURL(b);});";
                    webView.evaluateJavascript(js, null);
                } else if (url != null) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception ignored) {
                    }
                }
            }
        });

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQ);
        }

        webView.loadUrl(APP_URL);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQ && pendingWebPermission != null) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingWebPermission.grant(pendingWebPermission.getResources());
            } else {
                pendingWebPermission.deny();
            }
            pendingWebPermission = null;
        }
    }

    private void saveDataUrl(String dataUrl, String defaultName, String mimeType) {
        try {
            int comma = dataUrl.indexOf(',');
            if (comma < 0) return;
            String meta = dataUrl.substring(5, comma);
            String base64Part = dataUrl.substring(comma + 1);
            String mime = mimeType != null && !mimeType.isEmpty() ? mimeType : meta.split(";")[0];
            String ext = mime.contains("png") ? ".png"
                    : mime.contains("sheet") ? ".xlsx"
                    : mime.contains("csv") ? ".csv" : "";
            String fileName = defaultName.endsWith(ext) ? defaultName : defaultName + ext;
            byte[] bytes = Base64.decode(base64Part, Base64.DEFAULT);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, mime);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        if (os != null) os.write(bytes);
                    }
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                File out = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                }
            }
            runOnUiThread(() -> Toast.makeText(this, "Saved to Downloads: " + fileName, Toast.LENGTH_LONG).show());
        } catch (Exception e) {
            runOnUiThread(() -> Toast.makeText(this, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
        }
    }

    private class DownloadBridge {
        @JavascriptInterface
        public void openNativeQrScanner() {
            runOnUiThread(() -> {
                ScanOptions options = new ScanOptions();
                options.setCaptureActivity(PortraitCaptureActivity.class);
                options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
                options.setPrompt("");
                options.setCameraId(0);
                options.setBeepEnabled(false);
                options.setBarcodeImageEnabled(false);
                options.setOrientationLocked(true);
                nativeQrLauncher.launch(options);
            });
        }

        @JavascriptInterface
        public void saveBase64(String dataUrl, String fileName, String mimeType) {
            saveDataUrl(dataUrl, fileName, mimeType);
        }

        @JavascriptInterface
        public void sharePassImage(String dataUrl, String fileName, String title, String text) {
            try {
                int comma = dataUrl.indexOf(',');
                if (comma < 0) return;
                byte[] bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT);
                String safeName = (fileName != null && !fileName.isEmpty()) ? fileName : "Parking-Pass.png";
                File shareDir = new File(getCacheDir(), "shared_passes");
                if (!shareDir.exists()) shareDir.mkdirs();
                File outFile = new File(shareDir, safeName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                }
                Uri contentUri = FileProvider.getUriForFile(
                        MainActivity.this,
                        getPackageName() + ".fileprovider",
                        outFile
                );
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("image/png");
                shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
                if (title != null && !title.isEmpty()) shareIntent.putExtra(Intent.EXTRA_SUBJECT, title);
                if (text != null && !text.isEmpty()) shareIntent.putExtra(Intent.EXTRA_TEXT, text);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(shareIntent, "Share Parking Pass")));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Share failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
