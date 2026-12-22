# Prof. NEET — Play Store Ready Listing & Copy-Paste Guide

Everything inside the app code, build setup, privacy policy, and store graphics has already been prepared for you.

---

## 1. Ready-to-Upload Play Store Assets (already generated!)
- **App Icon (512×512 PNG)**: `playstore/app_icon_512.png`
- **Feature Graphic (1024×500 PNG)**: `playstore/feature_graphic_1024x500.png`
- **Privacy Policy HTML (for GitHub Pages)**: `docs/privacy-policy.html`
  - After pushing to GitHub, go to **GitHub Repo → Settings → Pages → Source: Deploy from a branch → Branch: `main` / `/docs` → Save**.
  - Your live Privacy Policy URL will be:
    `https://akashsisodiya982-ops.github.io/Neet-worl-/privacy-policy.html`

---

## 2. Copy-Paste Play Store Listing Text (Policy Compliant)

- **App Name** (10/30 chars):
  `Prof. NEET`

- **Short Description** (76/80 chars):
  `NEET-UG AI study mentor for Physics, Chemistry & Biology drills and notes.`

- **Full Description**:
  ```
  Prof. NEET is an independent AI-assisted study companion built to help NEET-UG aspirants master Physics, Chemistry, and Biology with NCERT-anchored clarity and exam-hall speed.

  Key Features:
  • AI Mentor Chat (English & Hinglish): Ask doubts, explore tricky concepts, and get structured step-by-step explanations anchored to standard scientific terminology and NCERT Class 11 & 12 concepts.
  • 4-Part Doubt Solver: Upload a question photo using Android's Photo Picker or type your doubt to break down Core Concept, Step-by-Step Solution, Why Other Options Are Wrong, and a Fast Exam Shortcut.
  • Interactive Drills & Mock Practice: Practice MCQs, Assertion-Reason, and Statement-based questions with instant feedback, trap detection, and negative-marking mock scoring.
  • PDF Audio Reader & Study Mode: Open your own study PDFs via the system file picker, read line-by-line with voice narration, translate lines between English and Hinglish, and pause anytime to ask cross-questions.
  • Spaced Repetition & Revision Notes: Save important traps, shortcuts, and bookmarks locally and review them on a structured 1-3-7-21 day recall schedule.
  • Formula Vault & Daily Mission Tracker: Stay consistent with daily study goals, error tagging, and quick formula lookups.

  Privacy & Permissions:
  • No account or login required — all notes, bookmarks, and progress stay on your device.
  • Only INTERNET permission is requested. Zero ads and zero broad gallery/storage/microphone permissions.

  Disclaimer:
  Prof. NEET is an independent educational tool and is not affiliated with, endorsed by, or officially connected to NTA, NMC, or NCERT.
  ```

- **App Category**: `Education`
- **Tags**: `Education`, `Exam prep`, `Study guides`
- **Developer Contact Email**: `akashsisodiya982@gmail.com`
- **Package Name**: `com.aistudio.profneet.kvrtxm`
- **Firebase / Google Cloud Project ID**: `gen-lang-client-0843910767`

---

## 3. Copy-Paste Play Console "App Content" Answers

| Section | Answer |
|---|---|
| **Privacy policy** | `https://akashsisodiya982-ops.github.io/Neet-worl-/privacy-policy.html` |
| **Ads** | `No, my app does not contain ads` |
| **App access** | `All or some functionality is restricted` → Explain: *"Paid-only app using Google Play Billing subscription `prof_neet_pro_monthly` (₹10 for 10-day all-access trial, then ₹100/month). Reviewers can test full access via Google Play License Testing / sandbox subscription."* |
| **Government apps** | `No` |
| **Financial features** | `My app doesn't provide any financial features` |
| **Health apps** | `My app doesn't have any health features` |
| **News app** | `No` |
| **Content Rating (IARC)** | Category: `Reference, News, or Educational` → Answer `No` to violence, gambling, profanity, mature content → Rating will be `Everyone / 3+` |
| **Target Audience** | `13–15`, `16–17`, `18 and over` (do NOT select under 13 unless you complete Families Policy review) |

### Data Safety Answers (copy exactly)
- Does your app collect or share any of the required user data types? → **Yes** (because user prompts/photos sent to Gemini AI are processed transiently over HTTPS and Play Integrity checks device authenticity)
- Is all of the user data collected by your app encrypted in transit? → **Yes**
- Do you provide a way for users to request that their data is deleted? → **Yes** (in-app "Clear Local Study Data" + uninstall; AI prompts are processed only to return the response and no user account exists)
- Data types to declare as **Collected (Ephemeral / App functionality only, NOT shared for ads)**:
  - **Messages → Other in-app messages** (only user prompts sent to AI Mentor/Doubt Solver; purpose: *App functionality*)
  - **Photos and videos → Photos** (optional — only when user picks a question photo to solve; purpose: *App functionality*)
  - **App info and performance → Diagnostics** (optional/Play Integrity attestation signals; purpose: *Fraud prevention, security, and compliance*)
  - Everything else (Location, Contacts, Audio files, Financial, Personal info, Device IDs for ads): **Not collected**.

---

## 4. Only 3 Final Steps Left (Requires Your Google Login — Phone Friendly)

1. **Get your signed `.aab` file**
   - Push this repo using the **GitHub** button.
   - In AI Studio, open **Settings / Export → Generate AAB** to download your signed `.aab` (no PC needed).
   - *(Optional)* Or add `UPLOAD_KEYSTORE_BASE64`, `UPLOAD_STORE_PASSWORD`, and `UPLOAD_KEY_PASSWORD` to GitHub Secrets so GitHub Actions builds `Prof-NEET-playstore-release-aab` automatically.

2. **Upload `.aab` to Google Play Console & turn on Play Integrity**
   - Go to **play.google.com/console** → **Create app** (`Prof. NEET`).
   - Upload the `.aab` under **Testing → Internal testing** (keep **Play App Signing** enabled).
   - Open **Release → Setup → App integrity → Play Integrity API** → Link Cloud project **`gen-lang-client-0843910767`**.
   - Copy the **App signing key certificate → SHA-256** from **App integrity → App signing**.

3. **Paste SHA-256 into Firebase Console (1 time forever)**
   - Open **console.firebase.google.com** → Project **`gen-lang-client-0843910767`**.
   - **Project Settings → Your apps → Prof. NEET (`com.aistudio.profneet.kvrtxm`)** → **Add fingerprint** → Paste that **SHA-256** → Save.
   - **App Check → Apps → Prof. NEET** → Click **Play Integrity** → Enable & Save.

4. **Activate ₹10 (10-Day) + ₹100/Month Payments & Bank Payout**
   - In **Google Play Console → Setup → Payments profile**, add & verify your **Bank Account** (Google automatically transfers all subscription earnings straight to your bank account — UPI AutoPay, Cards & Net Banking work automatically in India!).
   - Open **Monetize with Play → Products → Subscriptions → Create subscription**:
     - **Product ID**: `prof_neet_pro_monthly`
     - **Name**: `Prof. NEET Pro`
   - **Add Base Plan**:
     - **Base Plan ID**: `monthly-100`
     - **Type**: Auto-renewing, **Billing period**: `1 month`
     - **Price (India)**: **`₹100.00`** → Activate!
   - **Add Offer** inside `monthly-100`:
     - **Offer ID**: `intro-10-for-10days`
     - **Eligibility**: New customer acquisition
     - **Phase**: Introductory price → Single payment → **`₹10.00`** for **`10 days`** → Activate!
   - *(Optional)* Add your Gmail under **License testing** in Play Console to test the checkout flow for free before launch.

5. **Final Play Store Requirements Before Public Release**
   - Upload **2–8 phone screenshots** taken from the running app (Icon `playstore/app_icon_512.png` and Feature Graphic `playstore/feature_graphic_1024x500.png` are already ready).
   - If your Play Developer account is a new personal account, complete **Closed Testing with 12 testers opted in for 14 continuous days** before applying for Production access.

Done! After that, every single user who installs **Prof. NEET** from Google Play Store will verify automatically AND pay via Google Play straight into your bank account!
