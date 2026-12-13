# Langkah yang harus kamu lakukan sendiri (butuh akun Firebase / keystore kamu)

## 1. Pasang Firebase (wajib untuk login & simpan data online)
1. Buka console.firebase.google.com -> Add project.
2. Add app -> Android, package name: `com.example.linkguard`.
3. Download `google-services.json` -> taruh di folder `app/` (sejajar `app/build.gradle.kts`).
4. Build -> Authentication -> Sign-in method -> aktifkan **Email/Password**.
5. Build -> Firestore Database -> Create database, lalu di tab Rules tempel:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == uid;
    }
  }
}
```
6. Android Studio -> Sync Gradle. Plugin google-services otomatis aktif begitu file JSON ada.
   (Kalau Sync protes soal versi plugin `com.google.gms.google-services` di build.gradle.kts root,
   naikkan versinya ke yang terbaru.)

## 2. Build APK release yang ditandatangani
```
keytool -genkey -v -keystore linkguard-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias linkguard
cp keystore.properties.example keystore.properties    # lalu isi password-nya
./gradlew assembleRelease
```
Hasil: `app/build/outputs/apk/release/app-release.apk`. Simpan keystore & passwordnya baik-baik, jangan di-commit.

## 3. Distribusi (pilih salah satu)
- GitHub Releases: `git init` -> commit bertahap -> push -> Releases -> Draft new release -> upload APK -> salin link.
- Firebase App Distribution: upload APK di console, undang email dosen.

## 4. Tes sebelum dikumpulkan
- Daftar akun baru -> login -> analisis link -> simpan -> cari/filter -> edit catatan -> hapus -> logout -> buka app lagi.
- Tes email salah / password salah / email sudah terdaftar / mode pesawat.
- Android 13+: analisis link berisiko tinggi -> muncul dialog izin notifikasi; coba tolak, app harus tetap jalan.
- Putar layar di tiap halaman.
