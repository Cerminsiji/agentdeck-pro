# AgentDeck Pro

AgentDeck Pro adalah aplikasi Android orisinal untuk mengelola beberapa slot akun Muse dan mengoordinasikan pekerjaan multi-agent secara lokal dari satu perangkat.

Proyek ini terinspirasi oleh daftar fitur publik aplikasi multi-akun Muse, tetapi **bukan** salinan Musenatix atau muse-multi. Kode, nama paket, struktur UI, dan implementasinya dibuat sendiri. Proyek ini tidak membuka kunci APK berbayar, tidak mengambil aset pihak lain, dan tidak mengklaim afiliasi dengan Meta, Muse, Musenatix, atau muse-multi.

## Fitur MVP

- Multi-slot akun Muse dengan URL awal yang dapat diubah.
- WebView per slot memakai `androidx.webkit.ProfileStore` bila didukung perangkat.
- Fallback jujur bila ProfileStore tidak didukung: slot memakai penyimpanan WebView bersama dan aplikasi menampilkannya di UI.
- Tambah, ubah, dan hapus slot.
- Membuka `https://muse.ai` atau URL lain per slot.
- Unduhan HTTP/HTTPS melalui `DownloadManager`.
- Unduhan `blob:` dan `data:` dari WebView ke folder Downloads.
- Broadcast transparan ke slot terpilih melalui antrean lokal, salin pesan, lalu buka slot tujuan untuk ditempel dan dikirim manual.
- Muse Talk tim lokal.
- Ruangan divisi.
- Mention `@NamaSlot` dengan pencatatan mention.
- Polling lokal per ruangan.
- Approval izin lokal dengan status menunggu, disetujui, atau ditolak.
- Stok konten lokal dengan status Draft, Siap, dan Terposting.
- Daftar skill lokal.
- Transfer skill melalui ekspor dan impor JSON lewat clipboard.
- Statistik aktivitas lokal.
- Proxy manual global dan per slot.
- Cek status VPN aktif dan IP publik.
- Cek update dari GitHub Releases dengan repo `owner/repo` yang dapat dikonfigurasi.
- Persistensi lokal memakai SharedPreferences dan JSON.

## Catatan penting tentang proxy

AndroidX `ProxyController` berlaku global untuk proses WebView, bukan terpisah untuk setiap WebView yang berjalan bersamaan. Karena itu AgentDeck Pro menyimpan konfigurasi proxy per slot, lalu menerapkan proxy slot yang terakhir dibuka. UI menampilkan batasan ini secara terbuka.

Proxy yang membutuhkan username/password belum didukung pada MVP ini. Gunakan proxy yang dapat diakses tanpa autentikasi, atau tambahkan mekanisme autentikasi yang aman pada pengembangan berikutnya. Jangan menyimpan kredensial proxy sebagai teks biasa.

## Catatan broadcast dan orkestrasi

AgentDeck Pro tidak menyuntikkan prompt ke WebView secara diam-diam. Broadcast bekerja secara transparan:

1. Pengguna menulis pesan.
2. Pengguna memilih slot tujuan.
3. Pesan disimpan sebagai antrean.
4. Pengguna menyalin pesan dan membuka slot tujuan.
5. Pengguna menempel serta mengirim pesan sendiri di halaman Muse.

Model ini lebih aman dan lebih tahan terhadap perubahan tampilan web dibandingkan otomatisasi DOM tersembunyi.

## Teknologi

- Kotlin
- Jetpack Compose
- Material 3
- AndroidX WebKit
- SharedPreferences + JSON
- `minSdk 26`
- `targetSdk 34`
- `compileSdk 34`
- Kompatibel dengan Android 11
- JDK 17
- Gradle 8.7
- Android Gradle Plugin 8.5.2
- Kotlin 2.0.20 dengan Compose Compiler Gradle Plugin

## Cara build

Prasyarat:

- JDK 17
- Android SDK Platform 34
- Android SDK Build-Tools yang kompatibel dengan AGP 8.5.2
- Gradle 8.7, atau Android Studio yang dapat membuat Gradle Wrapper

Repositori source ini menyertakan `gradle/wrapper/gradle-wrapper.properties`, tetapi tidak menyertakan `gradlew`, `gradlew.bat`, dan `gradle-wrapper.jar`. Bila Gradle 8.7 sudah terpasang, buat wrapper terlebih dahulu:

```bash
gradle wrapper --gradle-version 8.7
```

Setelah itu build debug APK:

```bash
./gradlew assembleDebug
```

APK debug berada di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Build release:

```bash
./gradlew assembleRelease
```

APK release belum ditandatangani dengan keystore produksi. Untuk distribusi, buat keystore sendiri, simpan di luar repositori, lalu tambahkan konfigurasi signing melalui file lokal atau secret CI. Jangan commit keystore, password, token, atau kredensial apa pun.

## Struktur proyek

```text
agentdeck-pro/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/skoni/agentdeckpro/
│       │   ├── MainActivity.kt
│       │   ├── AppUi.kt
│       │   ├── FeatureScreens.kt
│       │   ├── Models.kt
│       │   ├── Store.kt
│       │   ├── NetworkUtils.kt
│       │   └── WebSlotManager.kt
│       └── res/
├── gradle/wrapper/gradle-wrapper.properties
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── README.md
```

## Batasan MVP

- Data tim, konten, skill, approval, polling, dan statistik hanya tersimpan lokal di perangkat.
- Belum ada sinkronisasi antarperangkat atau backend tim.
- Belum ada file chooser khusus untuk unggahan file dari WebView.
- Statistik bukan data resmi dari server Muse; statistik dihitung dari aktivitas lokal aplikasi.
- Cek IP publik memakai layanan eksternal `api.ipify.org`.
- Cek update hanya membaca GitHub Releases dan membuka halaman release; instalasi update tidak dilakukan otomatis.
- Proxy per slot tidak dapat berjalan berbeda secara bersamaan karena batasan `ProxyController`.
- Sesi Muse disiapkan oleh pengguna sendiri di masing-masing slot.
- Ketersediaan ProfileStore dan ProxyController bergantung pada versi Android System WebView/Chrome di perangkat.

## Keamanan dan privasi

- State aplikasi disimpan di SharedPreferences privat aplikasi.
- State aplikasi dikecualikan dari cloud backup dan device transfer melalui aturan backup Android.
- Token acak dipakai untuk mengaitkan transfer unduhan blob dengan permintaan unduhan yang dibuat aplikasi.
- File blob ditulis ke Downloads melalui MediaStore pada Android 10 ke atas.
- Jangan membagikan ekspor JSON yang berisi instruksi sensitif, token, kata sandi, atau data pribadi.
- Periksa kembali izin dan kebijakan layanan pihak ketiga sebelum memakai banyak akun, proxy, atau VPN.

## Pengembangan berikutnya

- Backend sinkronisasi tim dan antrean tugas bersama.
- Paket tugas terstruktur untuk koordinator dan agent pekerja.
- File chooser dan unggahan lampiran dari WebView.
- Notifikasi approval dan mention.
- Ekspor/impor seluruh workspace.
- Signing release dan pipeline CI.
- Pengujian instrumen Android dan pengujian manual di Android 11.
