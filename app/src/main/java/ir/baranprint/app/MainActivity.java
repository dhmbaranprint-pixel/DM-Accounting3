
web.setWebViewClient(new WebViewClient() {
    @Override
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        if (url != null && url.toLowerCase().startsWith("tel:")) {
            try {
                Intent dial = new Intent(
                    Intent.ACTION_DIAL,
                    Uri.parse(url)
                );
                startActivity(dial);
            } catch (Exception ignored) {
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldOverrideUrlLoading(
            WebView view,
            android.webkit.WebResourceRequest request
    ) {
        Uri uri = request == null ? null : request.getUrl();

        if (uri != null && "tel".equalsIgnoreCase(uri.getScheme())) {
            try {
                Intent dial = new Intent(Intent.ACTION_DIAL, uri);
                startActivity(dial);
            } catch (Exception ignored) {
            }
            return true;
        }

        return false;
    }
});
