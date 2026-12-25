<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_home_brand.png" width="96" alt="RewireVPN logo">
</p>

# RewireVPN Open Source (বাংলা)

**RewireVPN Open Source** হলো **RewireVPN v0.9.0 — Rewire Glass 2.0** ভিত্তিক একটি স্বতন্ত্র, পরিবর্তিত Android VPN ক্লায়েন্ট। ডেভেলপাররা এটি পরীক্ষা, বিল্ড, পরিবর্তন করতে পারবেন এবং নিজের OpenVPN প্রোফাইল দিয়ে ব্যবহার করতে পারবেন।

- **পাবলিক সংস্করণের অ্যাপ্লিকেশন আইডি:** `com.tahmidx.vpn.community`
- **বেস ভার্সন:** `0.9.0` (`versionCode 11`), Rewire Glass 2.0
- **রিপোজিটরি:** [github.com/rewire-tech/RewireVPN-OpenSource](https://github.com/rewire-tech/RewireVPN-OpenSource)
- **অফিশিয়াল ওয়েবসাইট:** [https://vpn.rewire.bd](https://vpn.rewire.bd)

> **গুরুত্বপূর্ণ:** এটি অফিশিয়াল প্রোডাকশন APK (`com.tahmidx.vpn`)-এর হুবহু সোর্স স্ন্যাপশট নয়। ওপেন-সোর্স সংস্করণে বাধ্যতামূলক সোশ্যাল মিডিয়া ফলো গেট এবং প্রাইভেট রিওয়্যার ব্যাকএন্ড/ক্যাটালগ সরানো হয়েছে; ব্যবহারকারীর ইমপোর্ট করা প্রোফাইল ডিভাইসেই এনক্রিপ্ট করে সংরক্ষিত হয়।

## বৈশিষ্ট্য

- Android Storage Access Framework (SAF) দিয়ে স্থানীয় `.ovpn` প্রোফাইল ইমপোর্ট।
- স্টোরেজের আগে প্রোফাইল যাচাই; Android Keystore AES-GCM কী দিয়ে অ্যাপ-প্রাইভেট স্টোরেজে এনক্রিপ্টেড সংরক্ষণ।
- ম্যানুয়াল প্রোফাইল সংযোগ এবং স্বয়ংক্রিয় র‍্যান্ডম প্রোফাইল নির্বাচন (সীমিত পুনঃচেষ্টা ও সাম্প্রতিক ব্যর্থতা এড়ানো)।
- প্রোফাইল ফেভারিট, প্রোফাইল মুছে ফেলা এবং নির্বাচিত প্রোফাইলের অবস্থা।
- পুনর্নির্মিত OpenVPN 3 নেটিভ ইঞ্জিন (ARM64-v8a ও ARMv7/armeabi-v7a) দিয়ে VPN সংযোগ/বিচ্ছিন্ন করা।
- Rewire Glass 2.0 ইন্টারফেস: Home, Locations, Insights (Speed Test, Data Usage, History), Settings, Privacy & Protection, DNS, Split Tunnelling, ডার্ক/লাইট থিম ও Reduce Motion।
- ডিভাইসেই সংরক্ষিত লাইভ ট্রাফিক মনিটরিং ও Data Usage অ্যানালিটিক্স।
- পাবলিক Cloudflare এন্ডপয়েন্ট ব্যবহার করে Internet Speed Test ও Speed Test History।
- DNS প্রোভাইডার নির্বাচন, কাস্টম DNS, Ad blocking, Split tunnelling এবং Android Always-on VPN/lockdown-ভিত্তিক Kill Switch।
- Quick Settings টাইল দিয়ে সংযোগ/বিচ্ছিন্নকরণ; Android VPN consent এখনও প্রয়োজন।
- কোনো অ্যাকাউন্ট, রেজিস্ট্রেশন, অ্যানালিটিক্স, বিজ্ঞাপন SDK বা বাধ্যতামূলক সোশ্যাল মিডিয়া গেট নেই।

## Android সামঞ্জস্যতা

- সর্বনিম্ন: **Android 8.0 (API 26)**
- Target / compile SDK: **35**
- নেটিভ ABI: **arm64-v8a**, **armeabi-v7a**
- x86/x86_64 VPN ইঞ্জিন নেই; রিলিজ বিল্ডে ডিবাগ smoke লাইব্রেরি নেই।
- Kotlin 2.1.0, Jetpack Compose BOM 2025.02.00 / Material3, Android Gradle Plugin 8.8.2, Gradle 8.10.2, JDK 21, NDK 27.0.12077973, CMake 3.22.1।

## বিল্ডের পূর্বশর্ত

- JDK 21
- Android SDK platform 35 ও build-tools 35.0.0
- Android NDK `27.0.12077973`, SDK CMake `3.22.1`, Ninja `1.10.2`
- Git (প্যাচ প্রয়োগের জন্য) এবং PowerShell 5.1+ / PowerShell 7+
- Gradle ডিপেন্ডেন্সির জন্য Google Maven / Maven Central এবং নেটিভ সোর্স আর্কাইভের জন্য GitHub অ্যাক্সেস (স্থানীয় ক্যাশ থাকলে ইন্টারনেট ছাড়াও সম্ভব)

বিস্তারিত [`docs/BUILD.md`](docs/BUILD.md)-এ আছে।

## দ্রুত বিল্ড

```powershell
cd third_party
.\build-mbedtls-arm64.ps1 -Abi arm64-v8a
.\build-openvpn3-arm64.ps1  -Abi arm64-v8a
.\build-mbedtls-arm64.ps1 -Abi armeabi-v7a
.\build-openvpn3-arm64.ps1  -Abi armeabi-v7a

cd ..
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

ডিবাগ APK: `app/build/outputs/apk/debug/app-debug.apk`। রিলিজ বিল্ড ডিফল্টভাবে আনসাইনড এবং প্রাইভেট প্রোডাকশন সাইনিং কী ছাড়াই করা যায়। নিজের কী দিয়ে সাইন করতে `keystore.properties.example` দেখুন; কখনোই আসল কী/পাসওয়ার্ড কমিট করবেন না।

## ইনস্টলেশন

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

অথবা সাইন করা APK ডিভাইসে কপি করে সিস্টেম প্যাকেজ ইনস্টলার দিয়ে ইনস্টল করুন। পাবলিক সংস্করণের আলাদা অ্যাপ্লিকেশন আইডি থাকায় এটি অফিশিয়াল অ্যাপের পাশাপাশি ইনস্টল হয়; অফিশিয়াল অ্যাপের ওপর আপগ্রেড হিসেবে বসে না।

## OpenVPN প্রোফাইল ইমপোর্ট

1. অ্যাপে **Locations** খুলুন।
2. **Import .ovpn profile** চাপুন এবং ডকুমেন্ট পিকার থেকে `.ovpn` ফাইল নির্বাচন করুন।
3. ফাইলটি UTF-8, সর্বোচ্চ 512 KiB, `.ovpn` এক্সটেনশনসহ হতে হবে এবং `ProfileValidator`-এর অনুমোদিত তালিকা পাস করতে হবে।
4. যাচাইয়ের পর প্রোফাইল Android Keystore AES-GCM কী দিয়ে এনক্রিপ্ট করে অ্যাপ-প্রাইভেট স্টোরেজে রাখা হয়। প্রোফাইলের লেখা লগ বা প্রেফারেন্সে যায় না।
5. প্রোফাইল নির্বাচন করুন (বা **Automatic** দিয়ে র‍্যান্ডম নির্বাচন) এবং সংযোগ করুন। প্রথমবার Android VPN অনুমতি চাইবে।
6. প্রোফাইল মুছতে **Locations** থেকে **Remove selected profile** ব্যবহার করুন; আগে সংযোগ বিচ্ছিন্ন করুন।

### সমর্থিত প্রমাণীকরণ

- সমর্থিত: ভ্যালিডেটর পাস করা সার্টিফিকেট/কী-ভিত্তিক ক্লায়েন্ট OpenVPN প্রোফাইল (যেমন ইনলাইন `ca`, `cert`, `key` এবং `remote-cert-tls server` / `verify-x509-name`)।
- **স্থগিত/প্রত্যাখ্যাত:** ইউজারনেম/পাসওয়ার্ড (`auth-user-pass`) সমর্থন এই সংস্করণে নেই; ভ্যালিডেটর সেটি স্পষ্ট বার্তাসহ প্রত্যাখ্যান করে। প্রোফাইল ফাইলে পাসওয়ার্ড লিখে কাজ করার চেষ্টা করবেন না।
- অসমর্থিত: কী/সার্টিফিকেটের বাহ্যিক ফাইল রেফারেন্স, স্ক্রিপ্ট/প্লাগইন, ম্যানেজমেন্ট ইন্টারফেস, PKCS#12, `config`/`cd` এবং অনুমোদিত তালিকার বাইরের ডিরেক্টিভ।

## অফিশিয়াল প্রোডাকশন সংস্করণের সঙ্গে পার্থক্য

| বিষয় | অফিশিয়াল প্রোডাকশন | Open Source Edition |
|---|---|---|
| অ্যাপ্লিকেশন আইডি | `com.tahmidx.vpn` | `com.tahmidx.vpn.community` |
| সার্ভার তালিকা | রিওয়্যার প্রোডাকশন ক্যাটালগ/API | শুধু ব্যবহারকারীর স্থানীয় প্রোফাইল |
| ব্যাকএন্ড | Laravel API, রিলিজ ম্যানেজমেন্ট, ডায়নামিক কনফিগ | ব্যবহৃত বা অন্তর্ভুক্ত নয় |
| সোশ্যাল গেট | বাধ্যতামূলক Facebook ফলো গেট | সম্পূর্ণ বাদ; কোনো সোশ্যাল ভিজিট লাগে না |
| প্রোফাইল সংরক্ষণ | ব্যাকএন্ড থেকে শেয়ার্ড প্রোফাইল | ডিভাইসে এনক্রিপ্টেড লোকাল স্টোরেজ |
| আপডেট | ইন-অ্যাপ আপডেট সার্ভিস | নেই; নিজের ডিস্ট্রিবিউশন সোর্স থেকে ইনস্টল করুন |
| সাইনিং কী | রিওয়্যার প্রোডাকশন কী | স্থানীয় রিলিজের জন্য আপনার নিজের কী; প্রাইভেট কী লাগে না |

এই সংস্করণে Laravel, Filament, রিওয়্যার প্রোডাকশন API, সার্ভার ইনভেন্টরি, রিলিজ ব্যাকএন্ড, রেজিস্ট্রেশন বা Facebook/YouTube আনলক প্রয়োজন নেই। কোনো অপারেশনাল রিওয়্যার VPN প্রোফাইল বা ব্যাকএন্ড সোর্স অন্তর্ভুক্ত নেই।

## নেটিভ সোর্স বিল্ড

OpenVPN 3 Core ইঞ্জিন ও তার ডিপেন্ডেন্সিগুলো checksum-যাচাইকৃত পাবলিক সোর্স আর্কাইভ থেকে বিল্ড হয়; দেখুন [`docs/NATIVE_BUILD.md`](docs/NATIVE_BUILD.md), [`third_party/README.md`](third_party/README.md)। প্রয়োজনীয় আর্কাইভ না থাকলে ডাউনলোড ও SHA-256 যাচাই হয়। সোর্স ট্রিতে পূর্বনির্মিত লাইব্রেরি থাকা বাধ্যতামূলক নয়।

## অবদান, নিরাপত্তা ও গোপনীয়তা

- অবদান: [`CONTRIBUTING.md`](CONTRIBUTING.md)
- নিরাপত্তা রিপোর্ট: [`SECURITY.md`](SECURITY.md) — পাবলিক ইস্যুতে দুর্বলতার বিস্তারিত দেবেন না; প্রকৃত প্রোফাইল/কী/পাসওয়ার্ড পাঠাবেন না।
- গোপনীয়তা: [`PRIVACY.md`](PRIVACY.md) — কোনো অ্যানালিটিক্স/বিজ্ঞাপন/ট্র্যাকিং SDK নেই; প্রোফাইল, ইউজেজ, স্পিড-টেস্ট হিস্ট্রি ও পছন্দ ডিভাইসেই থাকে।

## লাইসেন্স

RewireVPN Open Source **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)**-এর অধীনে লাইসেন্সকৃত।

**Copyright (C) 2026 Rewire.**

দেখুন [`LICENSE`](LICENSE), [`COPYRIGHT`](COPYRIGHT), [`LICENSING.md`](LICENSING.md), [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) এবং [`licenses/`](licenses/)। থার্ড-পার্টি কম্পোনেন্টগুলো তাদের নিজ নিজ লাইসেন্স ও নোটিশের অধীনেই থাকবে। আলাদা অফিশিয়াল প্রোডাকশন APK রিলিজ ও তার corresponding-source/notices [`OFFICIAL_BINARY_LICENSING.md`](OFFICIAL_BINARY_LICENSING.md)-এ documented।

## জানা সীমাবদ্ধতা

- এই পরিবর্তিত সংস্করণের জন্য নতুন ফিজিক্যাল-ডিভাইস VPN টানেল পরীক্ষা করা হয়নি (মালিক পুনরাবৃত্ত ডিভাইস VPN পরীক্ষা ও পূর্ণ প্রোডাকশন রিগ্রেশন ম্যাট্রিক্স বাদ দেওয়ার অনুমোদন দিয়েছেন)।
- ইউজারনেম/পাসওয়ার্ড প্রোফাইল প্রত্যাখ্যাত/স্থগিত।
- লোকাল প্রোফাইলের জন্য Locations-এ লেটেন্সি প্রোবিং নেই (সার্ভার হোস্ট/পোর্ট ইনভেন্টরি নেই)।
- ইন-অ্যাপ রিমোট আপডেট বা প্রাইভেট রিওয়্যার ইনফ্রাস্ট্রাকচার নেই।
- ARM32 ও API 26 সামঞ্জস্যতা বিল্ড/ইউনিট টেস্টে যাচাইকৃত; এই সংস্করণে ফিজিক্যাল ডিভাইসে পরীক্ষিত নয়।
- লাইসেন্স অনুমোদন এবং প্রোডাকশন APK-এর আলাদা corresponding-source/notice বাধ্যবাধকতা প্রকাশনার আগে নিষ্পত্তি করতে হবে।

## অফিশিয়াল ওয়েবসাইট

[https://vpn.rewire.bd](https://vpn.rewire.bd)
