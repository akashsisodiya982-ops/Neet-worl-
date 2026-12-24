# Razorpay + Cloudflare Payment Verify Setup Guide (Phone-Friendly, Free Tier!)

Is setup se **₹10 for 10 days trial → ₹100/month** ka paisa seedha aapke bank account me aayega, aur app sirf real verified payment par hi unlock hogi. **Computer/laptop ki zaroorat nahi hai.**

---

## Step 1: Razorpay Account & Checkout Link Banayein
1. Phone browser me **https://razorpay.com** kholein → **Sign Up** (Free account) → Apna **PAN + Bank Account KYC** complete karein.
   *(Tip: KYC approve hone tak aap **Test Mode** me sab test kar sakte hain.)*
2. Razorpay Dashboard me **Subscriptions → Plans → Create Plan** (ya **Payment Links → Create Payment Link**) banayein:
   - **Recommended (Auto-renewing):** Plan = **₹100 / month**, Upfront/Trial charge = **₹10** (10 days ke baad auto-debit via UPI AutoPay / Card).
   - **Simple alternative (Manual monthly):** Payment Link ₹10 (10-day trial) aur ₹100 (monthly renewal).
3. Jo checkout link mile (`https://rzp.io/...`), usse copy karke save rakhein — yahi aapka GitHub Secret **`SUBSCRIPTION_CHECKOUT_URL`** banega.

---

## Step 2: Free Cloudflare Worker Banayein (5 Minute)
1. **https://dash.cloudflare.com** par free account banayein (100,000 requests/day bilkul free).
2. Left menu → **Storage & Databases → KV → Create** → Name: **`SUBSCRIPTIONS`** → Create.
3. Left menu → **Workers & Pages → Create → Create Worker** → Name: **`prof-neet-verify`** → **Deploy**.
4. Ab **Edit code** dabayein → purana code hata kar **`payment-backend/worker.js`** ka poora code copy-paste karein → **Deploy** dabayein.
5. Worker ke **Settings** me 2 cheezein set karein:
   - **Bindings → Add Binding → KV Namespace** → Variable name: **`SUBSCRIPTIONS`** → Namespace: **`SUBSCRIPTIONS`** → Save.
   - **Variables and Secrets → Add** (Type: **Secret** / Encrypt):
     - **`RAZORPAY_WEBHOOK_SECRET`** → Apna koi bhi strong random password banayein (e.g. 24+ characters) aur kahin safe note karein.
     - *(Optional par recommended)* **`RAZORPAY_KEY_ID`** → Razorpay → Settings → API Keys se.
     - *(Optional par recommended)* **`RAZORPAY_KEY_SECRET`** → Razorpay → Settings → API Keys se.
6. Aapke Worker ka URL mil jayega, jaise:
   `https://prof-neet-verify.<aapka-name>.workers.dev`
   - Browser me `https://prof-neet-verify.<aapka-name>.workers.dev/health` khol kar dekhein → `"ok": true` dikhe to server live hai!
   - GitHub Secret **`PAYMENT_VERIFY_URL`** = `https://prof-neet-verify.<aapka-name>.workers.dev/verify`

---

## Step 3: Razorpay Webhook Connect Karein
1. Razorpay Dashboard → **Account & Settings → Webhooks → Add New Webhook**.
2. **Webhook URL:** `https://prof-neet-verify.<aapka-name>.workers.dev/webhook`
3. **Secret:** Bilkul wahi **`RAZORPAY_WEBHOOK_SECRET`** jo Step 2 me Cloudflare me dala tha.
4. **Active Events** tick karein:
   - `subscription.activated`
   - `subscription.charged`
   - `subscription.cancelled`
   - `subscription.completed`
   - `subscription.halted`
   - `subscription.paused`
   - `payment.captured`
   - `refund.processed`
5. **Create Webhook** dabayein.

---

## Important Security Rules
- `RAZORPAY_KEY_SECRET` aur `RAZORPAY_WEBHOOK_SECRET` ko **sirf Cloudflare Worker** me rakhein — kabhi bhi GitHub repo, Android APK, ya chat me paste mat karein.
- Koi bhi student app me apna **Email**, **10-digit Phone number**, ya **`pay_...` / `sub_...` ID** daal kar **Verify Payment** dabayega to server seedha verify karke Pro unlock kar dega.
