# Prof. NEET — Complete Website APK Launch Guide (₹0 Play Store Fee!)

Google Play Console ($25 fee) cancel hai. Ye poora roadmap **pehle sab setup, aur APK build sabse LAST** ke order me hai.

---

## Step 1: Free Download Website Live Karein
1. Latest code GitHub par push karein.
2. GitHub repo → **Settings → Pages → Source: Deploy from a branch → Branch: `main` / `/docs` → Save**.
3. Live URLs:
   - Website: `https://akashsisodiya982-ops.github.io/Neet-worl-/`
   - Privacy Policy: `https://akashsisodiya982-ops.github.io/Neet-worl-/privacy-policy.html`

*(Website me App Icon, Banner, ₹10/10-day trial → ₹100/month pricing, activation steps, install steps, Privacy Policy link, aur Support email ready hain.)*

---

## Step 2: Payment & Verify Backend Setup (Razorpay + Free Cloudflare Worker)
Poora step-by-step phone guide: **`payment-backend/SETUP_GUIDE_HINGLISH.md`**
1. **Razorpay.com** par free account + PAN/Bank KYC → ₹10 (10-day trial) → ₹100/month checkout link (`SUBSCRIPTION_CHECKOUT_URL`) banayein.
2. **Cloudflare Dashboard** (free tier) par **`SUBSCRIPTIONS`** KV namespace + **`payment-backend/worker.js`** deploy karein.
3. Cloudflare Worker URL:
   - Webhook (Razorpay me lagayein): `https://<worker>.workers.dev/webhook`
   - Verify URL (GitHub Secret `PAYMENT_VERIFY_URL`): `https://<worker>.workers.dev/verify`
4. Security note: `RAZORPAY_WEBHOOK_SECRET` aur `RAZORPAY_KEY_SECRET` **sirf Cloudflare Worker** me rakhein — kabhi GitHub ya APK me nahi.

---

## Step 3: Apni Private APK Signing Key Banayein (Termux App on Phone)
```bash
pkg install openjdk-17 -y
keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 my-upload-key.jks > keystore_base64.txt
```
- `my-upload-key.jks` + password ko apne **private Google Drive** me backup rakhein (public repo/chat me kabhi mat dalein).

---

## Step 4: GitHub Actions me 5 Secrets Add Karein
**GitHub Repo → Settings → Secrets and variables → Actions → New repository secret**
*(AI Studio ke `Secrets` tab ko bilkul mat chhedna!)*

1. `UPLOAD_KEYSTORE_BASE64` — `keystore_base64.txt` ka poora text
2. `UPLOAD_STORE_PASSWORD` — keystore password
3. `UPLOAD_KEY_PASSWORD` — key password
4. `SUBSCRIPTION_CHECKOUT_URL` — Razorpay checkout link (`https://...`)
5. `PAYMENT_VERIFY_URL` — Cloudflare Worker verify URL (`https://.../verify`)

---

## Step 5 (LAST): Signed Website APK Build, Firebase OTP/SHA-256 & Publish!
1. **Firebase Console (`gen-lang-client-0843910767`):**
   - **Authentication → Sign-in method → Phone → Enable → Save** (taaki mobile OTP login kaam kare).
   - GitHub build log me printed **SHA-256** copy karein → **Project Settings → Prof. NEET (`com.aistudio.profneet.kvrtxm`) → Add fingerprint** me paste karein (reCAPTCHA + OTP dono ke liye zaroori hai).
2. GitHub → **Actions → Re-run all jobs** (ya `main` par run karein) → **`Prof-NEET-website-release-apk`** ban jayegi.
3. GitHub → **Releases → Create a new release** (Tag: `v1.0.0`) → `app-release.apk` (rename to `Prof-NEET.apk`) upload karke **Publish release** dabayein.
4. Website ka **"Download Android APK"** button automatically live download start kar dega!
