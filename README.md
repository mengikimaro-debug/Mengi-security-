# Meng Security

**Meng Security** ni programu ya ulinzi wa Android, usafishaji wa mfumo, udhibiti wa RAM & joto, kizuia matangazo/data (VPN), kufuli ya alama ya kidole, na kidhibiti cha kupakua faili kubwa kwa kasi ya juu (Multi-Thread).

## Vipengele Vikuu / Key Features

- **System & RAM Boost Service**: Hutumia `ActivityManager.getProcessMemoryInfo` kugundua michakato ya nyuma inayotumia RAM kubwa na kuachia kumbukumbu papo hapo (**Boost RAM**).
- **Android System Authority Hub**: Udhibiti wa Device Administrator (kufunga skrini, kuzuia kamera ya mfumo, kufuatilia majaribio ya nenosiri), mwangaza, muda wa skrini, auto-rotate, na Do Not Disturb.
- **Thermal & Cache Cleaner**: Ufuatiliaji wa joto la CPU/betri, onyo la joto kali, upunguzaji wa data kiotomatiki, na usafishaji wa cache.
- **Security & Privacy Audit**: Ukaguzi wa programu zilizosakinishwa, Root/ADB/Screen-Lock posture, na ripoti kamili inayoweza kushirikiwa.
- **Local VPN Ad & Data Blocker**: Kizuia matangazo (DNS Shield) na kizuia data kwa kila programu bila seva ya nje.
- **Turbo Download Manager**: Upakuaji wa faili kubwa kwa njia nyingi (`HttpURLConnection` Byte-Range threads) uliounganishwa na Chrome/Firefox/Opera.
- **Lugha Mbili / Bilingual**: Kiswahili & English + Android 16 Material You matte UI (Light/Dark).

---

## Jinsi ya Ku-Release Kwenye GitHub / How to Publish a GitHub Release

1. **Push kwenda GitHub** kupitia menyu ya mipangilio (Settings -> Push to GitHub) hapa Google AI Studio.
2. Kwenye GitHub repository yako:
   - Nenda **Actions** -> **Release Meng Security APK & AAB** -> **Run workflow** (andika mfano `v1.0.0`), **AU**
   - Unda tag mpya (`git tag v1.0.0 && git push origin v1.0.0`).
3. GitHub Actions itajenga faili la `.apk` na kuliweka moja kwa moja kwenye sehemu ya **Releases** ya GitHub.

### (Hiari) Kuweka Signed Release APK & AAB (Play Store Keystore)
Ili GitHub Actions itengeneze `app-release.apk` na `app-release.aab` iliyosainiwa na upload key yako (`upload` alias):
1. Badili keystore yako kuwa base64: `base64 -w 0 my-upload-key.jks`
2. Kwenye GitHub Repository -> **Settings -> Secrets and variables -> Actions**, ongeza:
   - `KEYSTORE_BASE64`
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`
