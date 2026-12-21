<div align="center">

<img src="app/src/main/res/drawable/app_icon_loglens_1797838499586.jpg" alt="LogLens App Icon" width="108" style="border-radius: 24px;" />

# LogLens

**AI-চালিত Android Diagnostic ও Logcat Analysis Tool**

Logcat ডাম্প, ক্র্যাশ স্ট্যাক ট্রেস, ANR রিপোর্ট কিংবা স্ক্রিনশট থেকে মুহূর্তেই **রুট কজ (Root Cause)**, **Kotlin কোড ফিক্স**, **JUnit রিগ্রেশন টেস্ট**, এবং **PDF/Markdown রিপোর্ট** তৈরি করুন — বাংলা বা ইংরেজিতে।

<p>
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform Android" />
  <img src="https://img.shields.io/badge/Kotlin-Compose%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin Jetpack Compose" />
  <img src="https://img.shields.io/badge/AI-Firebase%20AI%20Logic-FFCA28?style=for-the-badge&logo=firebase&logoColor=black" alt="Firebase AI Logic" />
  <img src="https://img.shields.io/badge/Storage-Room%20v4%20%2B%20DataStore-2DD4BF?style=for-the-badge" alt="Room and DataStore" />
</p>

<br />

<img src="app/src/main/res/drawable/img_loglens_hero_1797838500574.jpg" alt="LogLens Optical Diagnostic Banner" width="100%" />

</div>

---

## ✨ ওভারভিউ ও ভিজ্যুয়াল শোকেস

**LogLens** Android ডেভেলপার ও QA ইঞ্জিনিয়ারদের জন্য একটি আধুনিক ডার্ক-অবসিডিয়ান ডায়াগনস্টিক ককপিট। বড় ও জটিল Logcat ফাইল, ANR ট্রেস, `StrictMode` ভায়োলেশন এবং ক্র্যাশ স্ক্রিনশট বিশ্লেষণ করে এটি দ্রুত সমাধান বের করতে সাহায্য করে—কোনো সংবেদনশীল টোকেন বা ইমেইল AI-তে পাঠানোর আগেই লোকালি মাস্ক করে।

<div align="center">
  <img src="docs/images/features_showcase.jpg" alt="LogLens Features Showcase" width="100%" />
</div>

---

## 🚀 মূল ফিচারসমূহ

### 1. 🔍 Inspect (মাল্টি-সোর্স ইনপুট ও প্রাইভেসি গার্ড)
- **একাধিক ইনপুট মাধ্যম:** সরাসরি পেস্ট, ক্লিপবোর্ড পেস্ট, `.txt` / `.log` / `.zip` ফাইল ইমপোর্ট (Storage Access Framework), এবং ৪টি বাস্তবসম্মত স্যাম্পল ক্র্যাশ প্রিসেট (`FATAL`, `ANR`, `StrictMode`, `HTTP Crash`)।
- **ক্র্যাশ স্ক্রিনশট বিশ্লেষণ (Vision):** জিরো-পারমিশন Android Photo Picker দিয়ে স্ক্রিনশট যুক্ত করে ইমেজ থেকেই এরর ও স্ট্যাক ট্রেস শনাক্ত করা যায়।
- **Android Share-In সাপোর্ট:** যেকোনো অ্যাপ থেকে টেক্সট লগ বা স্ক্রিনশট সরাসরি **LogLens**-এ শেয়ার করা যায়।
- **লাইভ প্রাইভেসি রিডাকশন (Auto-Redact):** AI বিশ্লেষণের আগেই `Bearer` টোকেন, `JWT`, API Key, পাসওয়ার্ড/সিক্রেট, ইমেইল ও কার্ড নম্বর অটোমেটিক মাস্ক হয়।
- **কাস্টম রিডাকশন রুলস:** নিজস্ব টোকেন, ডোমেইন বা Regex প্যাটার্ন যোগ/মুছে ফেলার সুবিধা (DataStore-এ সংরক্ষিত), যা `[REDACTED_CUSTOM]` হিসেবে মাস্ক হয়।

### 2. 📋 Logs (স্মার্ট লগ এক্সপ্লোরার)
- **ভিজ্যুয়াল Severity Breakdown চার্ট:** কাস্টম Compose `Canvas` বার চার্টে `FATAL`, `ANR`, `ERROR`, `STRICTMODE`, `WARN`, `INFO` ইত্যাদির অনুপাত ও ক্লিকযোগ্য ফিল্টার।
- **Top Tags চিপস:** সবচেয়ে বেশি বার আসা ট্যাগে এক ট্যাপেই সার্চ ফিল্টার প্রয়োগ।
- **Regex সার্চ মোড (`.* Regex`):** ইনলাইন সিনট্যাক্স ভ্যালিডেশনসহ নিরাপদ Regex সার্চ।
- **অ্যাপ ফ্রেম বনাম Android SDK হাইলাইটিং:** নিজস্ব অ্যাপের কোড ফ্রেম আলাদা করে হাইলাইট ও শুধুমাত্র অ্যাপ ফ্রেম দেখার টগল।
- **ডুপ্লিকেট এরর গ্রুপিং:** একি ধরনের বারবার আসা এররগুলো `×N` হিট কাউন্ট ব্যাজসহ একত্রিত করার সুবিধা।
- **Device Properties কার্ড:** লগ থেকে স্বয়ংক্রিয়ভাবে এক্সট্রাক্ট করা মডেল, Android ভার্সন, API লেভেল, RAM, ABI এবং প্যাকেজ নাম।

### 3. 🤖 AI Fix (রুট কজ, কোড ফিক্স ও ফলো-আপ চ্যাট)
- **স্ট্রাকচার্ড ডায়াগনোসিস:** Executive Summary, Root Cause Analysis, Line-Level Insights, Actionable Code Fixes এবং Prevention Tips।
- **বাংলা ও English সাপোর্ট:** এক ট্যাপে আউটপুট ভাষা পরিবর্তন (DataStore-এ সংরক্ষিত)।
- **ওয়ান-ট্যাপ JUnit রিগ্রেশন টেস্ট জেনারেটর:** বর্তমান ক্র্যাশ রিপ্রোডিউস ও ফিক্স যাচাই করার জন্য Kotlin JUnit টেস্ট তৈরি এবং রিপোর্টে সংরক্ষণ।
- **ফলো-আপ AI চ্যাট:** নির্দিষ্ট ক্র্যাশ ও লগ কনটেক্সটের ওপর ভিত্তি করে সরাসরি প্রশ্নোত্তর, যা সেভড রিপোর্টের সাথেই স্থায়ীভাবে সংরক্ষিত থাকে।

### 4. 📄 Report (QA চেকলিস্ট, নোটস ও প্রফেশনাল এক্সপোর্ট)
- **ইন্টারেক্টিভ QA চেকলিস্ট:** চেকবক্স ও প্রগ্রেস বারসহ ভেরিফিকেশন ট্র্যাকিং।
- **ডেভেলপার নোটস ও স্ট্যাটাস ট্যাগ:** রিপ্রোডিউস স্টেপ, Jira/GitHub লিংক সংরক্ষণ এবং `OPEN` / `FIXED` / `IGNORED` স্ট্যাটাস পরিবর্তন।
- **Markdown ও Styled PDF এক্সপোর্ট:** নেটিভ `PdfDocument` ও `FileProvider`-এর মাধ্যমে মাল্টি-পেজ PDF তৈরি এবং শেয়ার। উভয় এক্সপোর্টেই **ডেভেলপার নোটস, সেভড AI চ্যাট Q&A, এবং JUnit রিগ্রেশন টেস্ট** যুক্ত থাকে।

### 5. 🕒 History (ক্র্যাশ ট্রেন্ডস, পিন ও তুলনা)
- **Crash Trends ড্যাশবোর্ড:** সংরক্ষিত সব রিপোর্টের `OPEN`/`FIXED`/`IGNORED` অনুপাত বার, ফিক্স রেট, সিভিয়ারিটি কাউন্ট এবং সবচেয়ে বেশি প্রভাবিত ডিভাইস।
- **সাইড-বাই-সাইড রিপোর্ট তুলনা (`Compare`):** যেকোনো ২টি সেভড রিপোর্ট (**A** বনাম **B**) নির্বাচন করে সিভিয়ারিটি ডেল্টা, মেটাডেটা, রুট কজ, নোটস, চ্যাট ও টেস্টের পার্থক্য তুলনা।
- **পিন ও ব্যাজ সিস্টেম:** গুরুত্বপূর্ণ রিপোর্ট পিন করে তালিকার শীর্ষে রাখা এবং `QA`, `chat`, `Note`, `Test` ব্যাজে এক নজরে তথ্য দেখা।

---

## 🔄 ডায়াগনস্টিক ওয়ার্কফ্লো ও আর্কিটেকচার

<div align="center">
  <img src="docs/images/workflow_pipeline.jpg" alt="LogLens Diagnostic Pipeline" width="100%" />
</div>

| ধাপ | প্রক্রিয়া | প্রযুক্তি |
| :--- | :--- | :--- |
| **১. ইনপুট** | Logcat টেক্সট, `.txt`/`.log`/`.zip` ফাইল, Android Share-In বা ক্র্যাশ স্ক্রিনশট | SAF `OpenDocument`, `PickVisualMedia`, `ACTION_SEND` |
| **২. পার্স ও রিডাক্ট** | Regex ভিত্তিক Logcat/ANR/StrictMode পার্সিং + ডিভাইস প্রপার্টি এক্সট্রাকশন + সিক্রেট মাস্কিং | `LogParserEngine`, `LogRedactor`, Custom Rules |
| **৩. AI বিশ্লেষণ** | স্ট্রাকচার্ড রুট কজ ডায়াগনোসিস, ফলো-আপ চ্যাট ও JUnit টেস্ট জেনারেশন | Firebase AI Logic (Gemini) + App Check |
| **৪. আউটপুট ও স্টোরেজ** | Styled PDF/Markdown এক্সপোর্ট, লোকাল হিস্টোরি, ট্রেন্ডস চার্ট ও রিপোর্ট তুলনা | `PdfDocument`, `FileProvider`, Room v4, DataStore |

---

## 🎨 ভিজ্যুয়াল গ্যালারি

| অ্যাপ আইকন | হিরো ব্যানার | এম্পটি হিস্টোরি আর্ট |
| :---: | :---: | :---: |
| <img src="app/src/main/res/drawable/app_icon_loglens_1797838499586.jpg" alt="LogLens Icon" width="140" /> | <img src="app/src/main/res/drawable/img_loglens_hero_1797838500574.jpg" alt="Hero Banner" width="260" /> | <img src="app/src/main/res/drawable/img_empty_history_1797838500571.jpg" alt="Empty History" width="140" /> |

> **ডিজাইন প্যালেট:** ডার্ক অবসিডিয়ান ব্যাকগ্রাউন্ড (`#0B0F17`), টিল প্রাইমারি অ্যাকসেন্ট (`#2DD4BF`), স্কাই সেকেন্ডারি (`#38BDF8`) এবং স্থানীয়ভাবে বান্ডেল করা গুগল ফন্ট (`Space Grotesk`, `Inter`, `JetBrains Mono`)। ডার্ক ও লাইট—দুটি থিমই সমর্থিত।

---

## 🛠️ টেকনোলজি স্ট্যাক

| স্তর | ব্যবহারিত লাইব্রেরি ও টুলস |
| :--- | :--- |
| **ভাষা ও UI** | Kotlin, Jetpack Compose, Material Design 3, Edge-to-Edge, Adaptive Layout (`NavigationBar` / `NavigationRail`) |
| **আর্কিটেকচার** | MVVM, `StateFlow`, `collectAsStateWithLifecycle`, Navigation Compose |
| **AI ও নিরাপত্তা** | Firebase AI Logic (Gemini), Firebase App Check (reCAPTCHA), লোকাল `LogRedactor` |
| **লোকাল ডাটাবেজ** | Room Database v4 (মাইগ্রেশন `1→2→3→4`) ও Jetpack Preferences DataStore |
| **এক্সপোর্ট** | নেটিভ Android `PdfDocument`, `FileProvider`, Markdown Generator |
| **টাইপোগ্রাফি** | `Space Grotesk`, `Inter`, `JetBrains Mono` (বান্ডেলড `.ttf` ফন্ট) |
| **টেস্টিং** | JUnit 4, Robolectric |

---

## 📁 প্রজেক্ট স্ট্রাকচার

```text
app/src/main/java/com/example/
├── MainActivity.kt              # Edge-to-edge শেল, Share-In হ্যান্ডলার ও Navigation
├── AppCheckInit.kt              # Firebase App Check ইনিশিয়ালাইজেশন
├── data/
│   ├── ai/                      # GeminiDiagnosticService (ডায়াগনোসিস, চ্যাট, টেস্ট)
│   ├── local/                   # Room Entity, DAO, Database v4, Repository, DataStore
│   ├── model/                   # LogEntry, AiDiagnosis, ReportStatus, ChatMessage
│   └── parser/                  # LogParserEngine, LogRedactor, SampleLogs
└── ui/
    ├── components/              # SeverityOverviewCard, CrashTrendsCard, ReportComparisonDialog,
    │                            # FollowUpChatCard, MarkdownExporter, PdfReportExporter
    ├── screens/                 # InspectScreen, LogExplorerScreen, AiFixScreen,
    │                            # ReportScreen, HistoryScreen
    ├── state/                   # LogLensUiState, LogLensViewModel
    └── theme/                   # Color, Type, Theme (Dark/Light)
docs/images/
├── features_showcase.jpg        # README ফিচার শোকেস ব্যানার
└── workflow_pipeline.jpg        # README ডায়াগনস্টিক পাইপলাইন ডায়াগ্রাম
```

---

## ⚙️ বিল্ড ও টেস্টিং

এই প্রজেক্টটি **Gradle (Kotlin DSL)** দিয়ে কনফিগার করা।

```bash
# ডিবাগ ইউনিট ও Robolectric টেস্ট চালান
./gradlew :app:testDebugUnitTest

# ডিবাগ APK বিল্ড করুন
./gradlew :app:assembleDebug
```

### প্রাইভেসি ও পারমিশন নীতিমালা
- কোনো ব্রড স্টোরেজ পারমিশন (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`) ব্যবহার করা হয় **না**।
- ফাইল ও স্ক্রিনশট নির্বাচনের জন্য যথাক্রমে Android **Storage Access Framework** ও জিরো-পারমিশন **Photo Picker** ব্যবহৃত হয়।
- PDF এক্সপোর্টের জন্য কেবল অ্যাপের নিজস্ব `cacheDir/reports/` ফোল্ডার `FileProvider` দিয়ে নিরাপদে শেয়ার করা হয়।

---

## 📦 GitHub থেকে অটোমেটিক APK রিলিজ

এই রিপোজিটরিতে `.github/workflows/android-release.yml` ওয়ার্কফ্লো যুক্ত করা হয়েছে, যা টেস্ট চালিয়ে স্বয়ংক্রিয়ভাবে APK এবং `SHA-256` চেকসাম ফাইলসহ **GitHub Release** প্রকাশ করে।

### রিলিজ করার ২টি উপায়
1. **ট্যাগ পুশ করে (অটোমেটিক):**
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
2. **GitHub Actions থেকে ম্যানুয়ালি:**
   - রিপোজিটরির **Actions → Android APK Release → Run workflow** নির্বাচন করুন।
   - `release_tag` (যেমন `v1.0.0`) লিখে রান করলেই Releases ট্যাবে APK যুক্ত হয়ে যাবে।

### Signed Release APK-এর জন্য GitHub Secrets (ঐচ্ছিক)
রিপোজিটরির **Settings → Secrets and variables → Actions** সেকশনে নিচের সিক্রেটগুলো যোগ করলে **Signed Release APK** তৈরি হবে। এগুলো না দেওয়া থাকলে ওয়ার্কফ্লোটি নিরাপদভাবে **Debug APK** তৈরি করে রিলিজ করবে।

| Secret নাম | বিবরণ |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-এনকোড করা `.jks` আপলোড কীস্টোর (`-alias upload` দিয়ে তৈরি) |
| `STORE_PASSWORD` | কীস্টোর পাসওয়ার্ড |
| `KEY_PASSWORD` | `upload` alias কী-এর পাসওয়ার্ড |
| `DEBUG_KEYSTORE_BASE64` | *(ঐচ্ছিক)* নির্দিষ্ট `debug.keystore`-এর Base64 |

