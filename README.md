# Gourinandan Offers – Android App

## APK डाउनलोड कसा करावा? (How to Download APK)

1. या GitHub पेजवर वरच्या मेन्यूमध्ये **Actions** टॅबवर जा आणि **Build Gourinandan Offers APK** हिरवा (✅) होईपर्यंत २–३ मिनिटे थांबा.
2. त्यानंतर:
   - **Releases** विभागातून **`Gourinandan-Offers.apk`** थेट डाउनलोड करा आणि फोनमध्ये इन्स्टॉल करा, **किंवा**
   - **Actions → नवीनतम बिल्ड → Artifacts → `Gourinandan-Offers-APK`** वर क्लिक करून डाउनलोड करा.

## Google Sign-In आणि Firebase साठी (एकदाच सेटअप)

AI Studio मधून GitHub वर Push करताना सुरक्षिततेसाठी `app/google-services.json` आणि `debug.keystore.base64` फाईल्स पाठवल्या जात नाहीत. त्यामुळे पूर्ण कार्यरत लॉगिन व Firebase ऑफर्ससाठी GitHub मध्ये:
1. **Settings → Secrets and variables → Actions → New repository secret** मध्ये जा.
2. **`GOOGLE_SERVICES_JSON`** नावाचे Secret तयार करून AI Studio मधील `app/google-services.json` मधील मजकूर पेस्ट करा.
3. **`DEBUG_KEYSTORE_BASE64`** नावाचे Secret तयार करून AI Studio मधील `debug.keystore.base64` मधील मजकूर पेस्ट करा.
4. नंतर **Actions → Build Gourinandan Offers APK → Run workflow** चालवा.
