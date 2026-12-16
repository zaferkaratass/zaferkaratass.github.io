package com.karatas.hadibilbakalim

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayInputStream

class MainActivity : ComponentActivity() {
    private lateinit var root: FrameLayout
    private var auth: FirebaseAuth? = null
    private var web: WebView? = null
    private lateinit var credentialManager: CredentialManager
    private lateinit var consent: ConsentInformation
    private var userId: String? = null
    private var ad: InterstitialAd? = null
    private var adLoadedAt = 0L
    private var adLoading = false
    private var adsInitialized = false
    private var adsInitializing = false
    private var adShowing = false
    private val handledRounds = LinkedHashSet<String>()
    private val appBackgroundColor = Color.rgb(9, 11, 32)
    private val gold = Color.rgb(255, 209, 106)
    private var activeGeneration = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(appBackgroundColor) }
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        credentialManager = CredentialManager.create(this)
        consent = UserMessagingPlatform.getConsentInformation(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web == null) finish() else js("window.onAndroidBack()")
            }
        })
        val firebase = FirebaseApp.initializeApp(this)
        if (firebase == null) {
            showLogin("Firebase yapılandırması eksik. Google girişini etkinleştirmek için uygulamaya google-services.json eklenmeli.", false)
            return
        }
        auth = FirebaseAuth.getInstance()
        val user = auth?.currentUser
        if (user == null) showLogin() else loadUser(user.uid)
    }

    private fun showLogin(message: String = "İlerlemen Google hesabına kaydedilir.", enabled: Boolean = true) {
        activeGeneration++
        destroyGame()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(20), dp(24), dp(20))
        }
        val title = TextView(this).apply {
            text = "🏆\nHadi Bil Bakalım"
            textSize = 32f
            gravity = Gravity.CENTER
            setTextColor(gold)
        }
        val desc = TextView(this).apply {
            text = message
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, dp(20), 0, dp(20))
        }
        val button = Button(this).apply {
            text = "Google ile giriş yap"
            isAllCaps = false
            isEnabled = enabled
            setOnClickListener { isEnabled = false; signIn() }
        }
        layout.addView(title)
        layout.addView(desc)
        layout.addView(button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)))
        root.addView(layout, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showLoading(message: String) {
        destroyGame()
        root.addView(TextView(this).apply {
            text = message
            textSize = 20f
            setTextColor(gold)
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun signIn() {
        val clientResource = resources.getIdentifier("default_web_client_id", "string", packageName)
        if (clientResource == 0 || auth == null) {
            showLogin("Google OAuth istemci ayarı bulunamadı. Firebase Google giriş ayarını kontrol edin.", false)
            return
        }
        lifecycleScope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(getString(clientResource)).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val result = credentialManager.getCredential(this@MainActivity, request)
                val credential = result.credential
                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    showLogin("Google hesabı doğrulanamadı. Tekrar deneyin.")
                    return@launch
                }
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                auth!!.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .addOnCompleteListener(this@MainActivity) { task ->
                        val user = auth?.currentUser
                        if (task.isSuccessful && user != null) loadUser(user.uid)
                        else showLogin("Google girişi tamamlanamadı. Bağlantınızı ve Firebase ayarını kontrol edin.")
                    }
            } catch (_: Exception) {
                showLogin("Google girişi tamamlanmadı. Tekrar deneyebilirsiniz.")
            }
        }
    }

    private fun stateDoc(uid: String) = FirebaseFirestore.getInstance()
        .collection("users").document(uid).collection("game").document("state")

    private fun loadUser(uid: String) {
        val generation = ++activeGeneration
        showLoading("Oyunun yükleniyor…")
        stateDoc(uid).get().addOnCompleteListener(this) { task ->
            if (generation != activeGeneration || auth?.currentUser?.uid != uid) return@addOnCompleteListener
            if (!task.isSuccessful) {
                showLoading("İlerlemen alınamadı.")
                val action = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    addView(Button(this@MainActivity).apply {
                        text = "Tekrar dene";setOnClickListener { loadUser(uid) }
                    })
                    addView(Button(this@MainActivity).apply {
                        text = "Çıkış";setOnClickListener { signOut() }
                    })
                }
                root.addView(action, FrameLayout.LayoutParams(-1, dp(65), Gravity.BOTTOM))
                return@addOnCompleteListener
            }
            val snapshot = task.result
            val saved = snapshot?.getString("snapshot") ?: "{}"
            val name = auth?.currentUser?.displayName ?: auth?.currentUser?.email ?: ""
            showGame(uid, saved, name, snapshot?.metadata?.isFromCache == true)
            requestConsent()
        }
    }

    private fun destroyGame() {
        web?.let { it.removeJavascriptInterface("AndroidGame");it.stopLoading();it.destroy() }
        web = null
        userId = null
        root.removeAllViews()
    }

    private fun showGame(uid: String, saved: String, name: String, cached: Boolean) {
        destroyGame()
        userId = uid
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        val url = "https://appassets.androidplatform.net/assets/index.html"
        val w = WebView(this).apply {
            setBackgroundColor(appBackgroundColor)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportMultipleWindows(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = WebChromeClient()
            addJavascriptInterface(GameBridge(uid), "AndroidGame")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                    request.url.toString() != url
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    return loader.shouldInterceptRequest(request.url)
                        ?: WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", mapOf(), ByteArrayInputStream(byteArrayOf()))
                }
                override fun onPageFinished(view: WebView, pageUrl: String) {
                    if (pageUrl == url && web === view && userId == uid) {
                        js("window.initialize(${JSONObject.quote(saved)},${JSONObject.quote(name)})")
                        status(if (cached) "Çevrimdışı kayıt yüklendi." else "☁ Google kaydı hazır")
                    }
                }
            }
        }
        web = w
        root.addView(w, FrameLayout.LayoutParams(-1, -1))
        w.loadUrl(url)
    }

    private inner class GameBridge(private val uid: String) {
        private fun active() = uid == userId && auth?.currentUser?.uid == uid && web != null
        @JavascriptInterface fun save(snapshot: String) = runOnUiThread {
            if (!active() || snapshot.length > 65536) return@runOnUiThread
            try {
                JSONObject(snapshot)
                status("☁ Kaydediliyor…")
                stateDoc(uid).set(mapOf(
                    "snapshot" to snapshot, "updatedAt" to FieldValue.serverTimestamp()
                ), SetOptions.merge()).addOnCompleteListener(this@MainActivity) {
                    if (active()) status(if (it.isSuccessful) "☁ Google hesabına kaydedildi" else "Bulut kaydı başarısız. Bağlantıyı kontrol edin.")
                }
            } catch (_: Exception) { status("Kayıt okunamadı.") }
        }
        @JavascriptInterface fun roundCompleted(roundId: String) = runOnUiThread {
            if (active() && roundId.length <= 80 && handledRounds.add(roundId)) {
                if (handledRounds.size > 200) handledRounds.remove(handledRounds.first())
                showAdThenResult()
            }
        }
        @JavascriptInterface fun logout() = runOnUiThread { if (active()) signOut() }
        @JavascriptInterface fun share() = runOnUiThread {
            if (active()) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Hadi Bil Bakalım — https://zaferkaratass.github.io/hadi-bil-bakalim/")
                }
                startActivity(Intent.createChooser(send, "Oyunu paylaş"))
            }
        }
        @JavascriptInterface fun privacy() = runOnUiThread {
            if (!active()) return@runOnUiThread
            if (consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
                UserMessagingPlatform.showPrivacyOptionsForm(this@MainActivity) { error ->
                    ad = null
                    if (error != null) Toast.makeText(this@MainActivity, "Gizlilik seçenekleri açılamadı.", Toast.LENGTH_SHORT).show()
                    initializeAds()
                }
            } else Toast.makeText(this@MainActivity, "Şu anda reklam gizliliği formu gerekmiyor.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun signOut() {
        activeGeneration++
        auth?.signOut()
        handledRounds.clear()
        destroyGame()
        lifecycleScope.launch {
            try { credentialManager.clearCredentialState(ClearCredentialStateRequest()) } catch (_: Exception) {}
            showLogin()
        }
    }

    private fun requestConsent() {
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(this, params, {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(this) { initializeAds() }
        }, { initializeAds() })
        initializeAds()
    }

    private fun initializeAds() {
        if (!consent.canRequestAds()) return
        if (adsInitialized) { preloadAd(); return }
        if (adsInitializing) return
        adsInitializing = true
        MobileAds.initialize(this) {
            runOnUiThread {
                adsInitializing = false
                adsInitialized = true
                preloadAd()
            }
        }
    }

    private fun preloadAd() {
        if (!adsInitialized || !consent.canRequestAds() || adLoading ||
            (ad != null && System.currentTimeMillis() - adLoadedAt < 55 * 60 * 1000)) return
        ad = null
        adLoading = true
        InterstitialAd.load(this, BuildConfig.INTERSTITIAL_ID, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    adLoading = false
                    ad = loaded
                    adLoadedAt = System.currentTimeMillis()
                }
                override fun onAdFailedToLoad(error: LoadAdError) { adLoading = false; ad = null }
            })
    }

    private fun showAdThenResult() {
        if (adShowing) return
        val loaded = ad
        ad = null
        if (loaded == null || !consent.canRequestAds() ||
            System.currentTimeMillis() - adLoadedAt >= 55 * 60 * 1000 || isFinishing) {
            js("window.showRoundResult()")
            preloadAd()
            return
        }
        adShowing = true
        val expectedUid = userId
        fun done() {
            if (!adShowing) return
            adShowing = false
            if (expectedUid == userId) js("window.showRoundResult()")
            preloadAd()
        }
        loaded.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = done()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = done()
        }
        try { loaded.show(this) } catch (_: Exception) { done() }
    }

    private fun js(script: String) { web?.evaluateJavascript(script, null) }
    private fun status(message: String) { js("window.syncStatus(${JSONObject.quote(message)})") }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onDestroy() { destroyGame();super.onDestroy() }
}
