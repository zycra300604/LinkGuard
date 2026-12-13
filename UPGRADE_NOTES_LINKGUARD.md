# LinkGuard – catatan upgrade

Perubahan pada paket ini:
- Profil: edit nama melalui Firebase Auth + Firestore, perubahan email dengan re-autentikasi dan verifikasi email, serta perubahan password dengan re-autentikasi.
- Dialog logout dengan konfirmasi.
- Pilihan tema gelap/terang/ikuti sistem disimpan di SharedPreferences.
- Palet siang dan malam dipisahkan melalui resource values dan values-night.
- Riwayat sudah memiliki pencarian, filter tingkat risiko, edit catatan, hapus dengan konfirmasi, dan detail.

## Sebelum rilis
1. Buka project di Android Studio dan lakukan Sync Gradle.
2. Pastikan `google-services.json` milik project Firebase yang benar tersedia di folder `app/`.
3. Uji registrasi, login, pemulihan sesi, CRUD riwayat, verifikasi email, ganti password, izin notifikasi, dan tema di perangkat fisik.
4. Konfigurasikan signing release memakai `keystore.properties` berdasarkan `keystore.properties.example`. Jangan membagikan keystore atau password.
5. Build `assembleRelease`, lalu pasang APK pada perangkat lain.

Catatan: APK rilis belum dapat dinyatakan teruji dari lingkungan ini jika Android SDK/build tool tidak tersedia.
