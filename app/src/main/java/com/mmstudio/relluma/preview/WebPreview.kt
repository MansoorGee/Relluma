package com.mmstudio.relluma.preview

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Loads a page in an invisible WebView (a real browser engine) and reads its
 * title, caption and main image after the page's scripts have run.
 * Used for Instagram / Facebook / TikTok, which hide previews from simple requests.
 */
object WebPreview {

    data class Result(val title: String?, val description: String?, val image: String?, val finalUrl: String?)

    private val mutex = Mutex()

    private const val JS = """
(function(){
  function m(p){var e=document.querySelector('meta[property="'+p+'"],meta[name="'+p+'"]');return e&&e.content?e.content:null;}
  var img=null;
  var emb=document.querySelector('img.EmbeddedMediaImage');
  if(emb) img=emb.currentSrc||emb.src;
  if(!img) img=m('og:image')||m('twitter:image');
  if(!img){var v=document.querySelector('video[poster]'); if(v&&v.poster) img=v.poster;}
  if(!img){
    var best=null,area=0;
    document.querySelectorAll('img').forEach(function(i){
      var w=i.naturalWidth||i.width||0,h=i.naturalHeight||i.height||0,a=w*h;
      if(i.src&&i.src.indexOf('http')==0&&a>area){area=a;best=i.currentSrc||i.src;}
    });
    if(area>=40000) img=best;
  }
  var cap=document.querySelector('.Caption');
  var capText=null;
  if(cap){
    var c=cap.cloneNode(true);
    c.querySelectorAll('.CaptionUsername,.CaptionComments').forEach(function(x){x.remove();});
    capText=(c.innerText||'').trim();
  }
  var user=document.querySelector('.UsernameText');
  return JSON.stringify({
    t:m('og:title')||document.title||null,
    d:capText||m('og:description')||m('description'),
    i:img,
    u:location.href,
    user:user?user.innerText:null
  });
})()
"""

    /** One page at a time; gives up after [timeoutMs]. */
    suspend fun extract(ctx: Context, url: String, timeoutMs: Long = 25_000): Result? = mutex.withLock {
        withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main) { load(ctx.applicationContext, url) }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun load(ctx: Context, url: String): Result? = suspendCancellableCoroutine { cont ->
        val handler = Handler(Looper.getMainLooper())
        val wv = WebView(ctx)
        var finished = false

        fun finish(r: Result?) {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            runCatching {
                wv.stopLoading()
                wv.destroy()
            }
            if (cont.isActive) cont.resume(r)
        }

        var last: Result? = null
        // Early reads finish only if an image was found; the last read always finishes.
        fun evaluate(final: Boolean) {
            if (finished) return
            wv.evaluateJavascript(JS) { raw ->
                val r = parse(raw)
                if (r != null) last = r
                if (final || r?.image != null) finish(last)
            }
        }

        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.mediaPlaybackRequiresUserGesture = true
        wv.layout(0, 0, 1080, 1920)
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, u: String) {
                // Pages can redirect several times; read the DOM shortly after the last load.
                handler.removeCallbacksAndMessages(null)
                handler.postDelayed({ evaluate(false) }, 2_500)
                handler.postDelayed({ evaluate(false) }, 6_000)
                handler.postDelayed({ evaluate(true) }, 10_000)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError,
            ) {
                // Network error on the page itself: don't read the browser's error page.
                if (request.isForMainFrame) finish(null)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val s = request.url.scheme
                return s != "http" && s != "https" // don't let pages jump into other apps
            }
        }
        // Safety net in case onPageFinished never fires.
        handler.postDelayed({ evaluate(true) }, 20_000)
        cont.invokeOnCancellation { handler.post { finish(null) } }
        wv.loadUrl(url)
    }

    private fun parse(raw: String?): Result? = runCatching {
        val json = JSONTokener(raw ?: return null).nextValue() as? String ?: return null
        val o = JSONObject(json)
        fun s(k: String) = if (o.isNull(k)) null else o.optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }
        val user = s("user")
        var title = s("t")
        val desc = s("d")
        // Instagram embed: build a title from the caption's first line.
        if (desc != null && user != null) {
            val first = desc.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            title = first?.take(140) ?: "@$user"
        }
        Result(title, desc, s("i"), s("u"))
    }.getOrNull()
}
