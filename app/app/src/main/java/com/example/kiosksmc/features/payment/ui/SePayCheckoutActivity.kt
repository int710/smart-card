package com.example.kiosksmc.features.payment.ui

import android.app.Activity
import android.os.Bundle
import android.webkit.*
import android.widget.*
import android.view.ViewGroup
import java.net.URI
import com.example.kiosksmc.BuildConfig

/** Hosted checkout with normal TLS validation and no native JavaScript bridge. */
class SePayCheckoutActivity : Activity() {
    private var web: WebView? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url=intent.getStringExtra("url").orEmpty()
        val base=intent.getStringExtra("server").orEmpty()
        if (!validInitialCheckout(url,base,BuildConfig.DEBUG)) { finish(); return }
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(layout) { v,insets ->
            val bars=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom)
            insets
        }
        val close=Button(this).apply { text="Quay lại Smart Locker";setOnClickListener { finish() } }
        layout.addView(close)
        val view=WebView(this)
        web=view
        view.settings.apply {
            javaScriptEnabled=true
            domStorageEnabled=true
            allowFileAccess=false
            allowContentAccess=false
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
        }
        view.webViewClient=object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v:WebView, request:WebResourceRequest):Boolean {
                val target=request.url.toString()
                return !allowedCheckoutNavigation(target,base,BuildConfig.DEBUG)
            }
            override fun onReceivedError(v:WebView,request:WebResourceRequest,error:WebResourceError) {
                if(request.isForMainFrame) Toast.makeText(this@SePayCheckoutActivity,"Không tải được trang. Kiểm tra kết nối server và thử lại.",Toast.LENGTH_LONG).show()
            }
        }
        layout.addView(view,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1f))
        setContentView(layout)
        view.loadUrl(url)
    }
    override fun onDestroy() { web?.apply { stopLoading();destroy() };web=null;super.onDestroy() }
}
internal fun validInitialCheckout(url:String,base:String,debug:Boolean):Boolean =
    runCatching {
        val u=URI(url);val b=URI(base)
        u.userInfo==null && u.fragment==null && u.query==null &&
            u.scheme==b.scheme && u.authority==b.authority && u.host!=null &&
            (u.scheme=="https" || debug && u.scheme=="http") &&
            u.path.matches(Regex("/payments/sepay/checkout/[a-f0-9-]{36}"))
    }.getOrDefault(false)

internal fun allowedCheckoutNavigation(url:String,base:String,debug:Boolean):Boolean =
    runCatching {
        val u=URI(url);val b=URI(base)
        if(u.userInfo!=null || u.host==null) false
        else if(u.scheme==b.scheme && u.authority==b.authority)
            (u.scheme=="https" || debug && u.scheme=="http") &&
                (u.path=="/payments/sepay/return" || validInitialCheckout(url,base,debug))
        else u.scheme=="https" && (u.host=="sepay.vn" || u.host.endsWith(".sepay.vn"))
    }.getOrDefault(false)
