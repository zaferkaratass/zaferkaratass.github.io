# Hadi Bil Bakalım — Android 1.0.0

Karataş Software. Android paketi: `com.karatas.hadibilbakalim`. Android 6.0 ve üzeri.

Onaylanan web oyununun tasarımı korunarak, yerel WebView içine alınmıştır. 300 soru; her seviyede 50 genel kültür, 25 coğrafya, 25 matematik. 10 saniye, 10 soru/tur, 10 tur/seviye, doğru başına 10/20/30 puan. Her seviyede karıştırılmış soru sırası son tur tamamlanana kadar korunur; 10/10 ise kupa. Bitirilen turların ilerlemesi, toplam puan, rekor ve kupalar Google hesabındaki Firestore kaydında tutulur.

## Firebase (zorunlu Google oturumu)
1. Firebase Console'da yeni **Hadi Bil Bakalım** projesi oluşturun.
2. Android uygulamasını **com.karatas.hadibilbakalim** paketiyle ekleyin.
3. Android Studio'da Gradle `signingReport` çalıştırın. Kullanılacak debug veya release sertifikasının SHA-1 ve SHA-256 değerlerini Firebase Project Settings > Android app kısmına ekleyin. Google Play yayımlamasında Play App Signing sertifikasını da ekleyin.
4. Authentication > Sign-in method > Google etkinleştirin. Firestore Database'i oluşturun.
5. Güncel **google-services.json** dosyasını `app/google-services.json` olarak yerleştirin (Git'e yüklenmez). Dosya, Google OAuth web istemci kimliğini içermelidir.
6. Bu yeni Firebase projesine `firestore.rules` dosyasını yayınlayın. CLI kullanıyorsanız önce doğru proje seçili olduğunu doğrulayın: `firebase deploy --only firestore:rules --project PROJE_KIMLIGI`.

Yapılandırma yoksa APK derlenebilir, ancak zorunlu Google girişi çalışmaz; uygulama açıkça eksik yapılandırma bilgisini gösterir, oyunu açmaz. Kullanıcı hesabı başına tek ilerleme kaydı bulunur. İlk giriş ve ilk bulut yüklemesi için internet gerekir; Firestore çevrimdışı cache ile sonraki kayıtları senkronlar. Aynı anda farklı cihazlardan yapılan oyunlarda son yazılan kayıt geçerlidir. Bu yüzden eşzamanlı rekabet/leaderboard için sunucu doğrulaması gerekir.

## AdMob
Varsayılan Google test App ID ve interstitial test reklam kimliği kullanılır; gerçek gelir oluşturmaz. Her tamamlanan turun doğal geçişinde reklam hazırsa gösterilir; kapanınca sonuç/kupa gösterilir. Yüklenemezse veya izin yoksa oyun bekletilmez. UMP gizlilik onayı kontrolü eklenmiştir.
Gerçek yayın için Gradle kullanıcı ayarlarında/secrets'ta:
- `HBB_ADMOB_APP_ID`
- `HBB_INTERSTITIAL_ID`
değerlerini girin. AdMob Privacy & messaging ayarlarını, hedef yaş grubunu ve çocuk politikalarını yayınlamadan önce tamamlayın. Hesap silme, gizlilik politikası, Google Play veri güvenliği formu ve imzalı AAB ayrıca yayın öncesi tamamlanmalıdır.

## Android Studio ile APK
JDK 17, Android SDK 35, Gradle 8.9, AGP 8.7.3. Projeyi Android Studio'da açın. Gradle Wrapper yoksa Android Studio'nun Gradle ayarından yerel Gradle 8.9 seçin veya terminalde Gradle 8.9 ile `gradle wrapper --gradle-version 8.9` çalıştırın. Sonra `gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). Çıktı: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions iş akışı debug APK ve imza raporu üretir. İsteğe bağlı repository secret: `HBB_GOOGLE_SERVICES_JSON` (ham JSON). CI debug imzası bir runner'dan diğerine farklı olabilir; gerçek giriş denemesi için tutarlı imza ve kayıtlı SHA gerekir. Üretim anahtarını asla GitHub dosyasına koymayın.

## Test
`node tests/check-game.cjs` (soru, hesaplama, tur, kupa ve kayıt geri yükleme kontrolleri). Gerçek Google giriş, Firestore, AdMob ve Android cihaz testi Firebase yapılandırması ve APK derlemesi gerektirir.
